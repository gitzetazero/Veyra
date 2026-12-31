// SPDX-License-Identifier: GPL-3.0-only
//! Downloads: many at once, checked against their hash, resumable by file and cancellable.

use std::{
    collections::HashSet,
    fs,
    io::{Read, Write},
    path::{Path, PathBuf},
    sync::{
        Mutex, PoisonError,
        atomic::{AtomicBool, AtomicU8, AtomicU64, AtomicUsize, Ordering},
    },
    thread,
    time::Duration,
};

use serde::{Serialize, de::DeserializeOwned};
use sha1::Digest;
use ureq::tls::{RootCerts, TlsConfig, TlsProvider};

use crate::{
    error::{Error, Result},
    files,
};

const WORKERS: usize = 16;
const ATTEMPTS: u32 = 4;
const JSON_LIMIT: u64 = 64 << 20;

/// What an installation is doing.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize)]
#[serde(rename_all = "camelCase")]
pub enum Step {
    /// Finding out what is missing.
    #[default]
    Checking,
    Downloading,
    /// Putting what was downloaded in place.
    Finishing,
    /// Horizon downloads itself, without saying how much is left.
    GettingHorizon,
    /// Horizon makes its files from Minecraft's.
    BuildingHorizon,
    SigningIn,
    Opening,
}

/// How far an installation is.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Progress {
    pub step: Step,
    /// Of this step. Missing if it cannot be measured.
    pub percent: Option<u8>,
    pub done_mb: u64,
    pub total_mb: u64,
}

/// Progress of an installation, shared with whoever shows it or cancels it.
#[derive(Debug, Default)]
pub struct Job {
    step: Mutex<Step>,
    done: AtomicU64,
    total: AtomicU64,
    shown: AtomicU8,
    cancelled: AtomicBool,
}

impl Job {
    pub fn cancel(&self) {
        self.cancelled.store(true, Ordering::Relaxed);
    }

    /// Fails if the job was cancelled. Call it between steps.
    pub fn check(&self) -> Result {
        if self.cancelled.load(Ordering::Relaxed) {
            return Err(Error::Cancelled);
        }
        Ok(())
    }

    /// Starts something that cannot be measured.
    pub fn step(&self, step: Step) {
        self.measure(step, 0);
    }

    fn measure(&self, step: Step, total: u64) {
        let mut now = self.step.lock().unwrap_or_else(PoisonError::into_inner);
        *now = step;
        self.total.store(total, Ordering::Relaxed);
        self.done.store(0, Ordering::Relaxed);
        self.shown.store(0, Ordering::Relaxed);
    }

    pub fn progress(&self) -> Progress {
        let step = self.step.lock().unwrap_or_else(PoisonError::into_inner);
        let total = self.total.load(Ordering::Relaxed);
        let mb = |bytes: u64| bytes.div_ceil(1_000_000);
        Progress {
            step: *step,
            percent: self.percent(),
            done_mb: mb(self.done.load(Ordering::Relaxed).min(total)),
            total_mb: mb(total),
        }
    }

    /// Below 100, and never goes back. `None` until there is something to download.
    fn percent(&self) -> Option<u8> {
        let total = self.total.load(Ordering::Relaxed);
        if total == 0 {
            return None;
        }
        let percent = self.done.load(Ordering::Relaxed).saturating_mul(100) / total;
        let percent = u8::try_from(percent).unwrap_or(99).min(99);
        Some(
            self.shown
                .fetch_max(percent, Ordering::Relaxed)
                .max(percent),
        )
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Hash {
    Sha1(String),
    Sha256(String),
    Sha512(String),
}

impl Hash {
    fn matches(&self, path: &Path) -> Result<bool> {
        let mut file = fs::File::open(path).map_err(Error::disk(path))?;
        let (mut hasher, wanted) = match self {
            Self::Sha1(hex) => (Hasher::sha1(), hex),
            Self::Sha256(hex) => (Hasher::Sha256(sha2::Digest::new()), hex),
            Self::Sha512(hex) => (Hasher::sha512(), hex),
        };
        let mut buffer = vec![0; 128 << 10];
        loop {
            match file.read(&mut buffer).map_err(Error::disk(path))? {
                0 => break,
                n => hasher.update(buffer.get(..n).unwrap_or_default()),
            }
        }
        Ok(hasher.hex().eq_ignore_ascii_case(wanted))
    }
}

enum Hasher {
    Sha1(sha1::Sha1),
    Sha256(sha2::Sha256),
    Sha512(Box<sha2::Sha512>),
}

impl Hasher {
    fn sha1() -> Self {
        Self::Sha1(sha1::Sha1::new())
    }
    fn sha512() -> Self {
        Self::Sha512(Box::default())
    }
    fn update(&mut self, bytes: &[u8]) {
        match self {
            Self::Sha1(h) => h.update(bytes),
            Self::Sha256(h) => sha2::Digest::update(h, bytes),
            Self::Sha512(h) => sha2::Digest::update(h.as_mut(), bytes),
        }
    }
    fn hex(self) -> String {
        match self {
            Self::Sha1(h) => hex(&h.finalize()),
            Self::Sha256(h) => hex(&sha2::Digest::finalize(h)),
            Self::Sha512(h) => hex(&sha2::Digest::finalize(*h)),
        }
    }
}

pub fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

pub fn sha1_of_bytes(bytes: &[u8]) -> String {
    let mut hasher = Hasher::sha1();
    hasher.update(bytes);
    hasher.hex()
}

/// SHA-1 of a file, as Modrinth identifies files.
pub fn sha1_of(path: &Path) -> Result<String> {
    let bytes = fs::read(path).map_err(Error::disk(path))?;
    let mut hasher = Hasher::sha1();
    hasher.update(&bytes);
    Ok(hasher.hex())
}

/// A file that has to be on disk.
#[derive(Debug, Clone)]
pub struct Download {
    pub url: String,
    pub path: PathBuf,
    pub hash: Option<Hash>,
    pub size: Option<u64>,
    pub executable: bool,
}

impl Download {
    pub fn new(
        url: impl Into<String>,
        path: PathBuf,
        hash: Option<Hash>,
        size: Option<u64>,
    ) -> Self {
        Self {
            url: url.into(),
            path,
            hash,
            size,
            executable: false,
        }
    }

    /// Whether the right file is already there. `thorough` also checks the hash, not only the size.
    fn is_done(&self, thorough: bool) -> Result<bool> {
        let Ok(data) = fs::metadata(&self.path) else {
            return Ok(false);
        };
        if !data.is_file() || self.size.is_some_and(|size| size != data.len()) {
            return Ok(false);
        }
        match &self.hash {
            Some(hash) if thorough || self.size.is_none() => hash.matches(&self.path),
            _ => Ok(true),
        }
    }
}

#[derive(Clone)]
pub struct Http(ureq::Agent);

impl Default for Http {
    fn default() -> Self {
        #[cfg(target_os = "linux")]
        {
            // If there is one already, it is fine too.
            let _ = rustls::crypto::aws_lc_rs::default_provider().install_default();
        }
        // The system's own TLS, except on Linux, where each distribution has another. Always the system's certificates.
        let tls = if cfg!(target_os = "linux") {
            TlsProvider::Rustls
        } else {
            TlsProvider::NativeTls
        };
        let config = ureq::Agent::config_builder()
            .https_only(true)
            .tls_config(
                TlsConfig::builder()
                    .provider(tls)
                    .root_certs(RootCerts::PlatformVerifier)
                    .build(),
            )
            .user_agent(concat!("veyra-launcher/", env!("CARGO_PKG_VERSION")))
            .timeout_connect(Some(Duration::from_secs(15)))
            .timeout_recv_response(Some(Duration::from_secs(30)))
            .timeout_per_read(Some(Duration::from_secs(30)))
            .max_idle_connections_per_host(WORKERS)
            .max_idle_connections(WORKERS * 2)
            .build();
        Self(config.into())
    }
}

impl Http {
    pub fn agent(&self) -> &ureq::Agent {
        &self.0
    }

    pub fn bytes(&self, url: &str) -> Result<Vec<u8>> {
        retry(|| {
            let mut response = self.0.get(url).call()?;
            response
                .body_mut()
                .with_config()
                .limit(JSON_LIMIT)
                .read_to_vec()
        })
        .map_err(|err| Error::network(url, err))
    }

    pub fn json<T: DeserializeOwned>(&self, url: &str) -> Result<T> {
        serde_json::from_slice(&self.bytes(url)?).map_err(Error::format(url))
    }

    pub fn post_json<T: DeserializeOwned>(&self, url: &str, body: &impl Serialize) -> Result<T> {
        let mut response = self
            .0
            .post(url)
            .send_json(body)
            .map_err(|e| Error::network(url, e))?;
        response
            .body_mut()
            .read_json()
            .map_err(|e| Error::network(url, e))
    }

    /// Gets every file that is missing or wrong. `thorough` checks the hashes of the ones already there.
    pub fn download(&self, list: Vec<Download>, thorough: bool, job: &Job) -> Result {
        let mut seen = HashSet::new();
        let list: Vec<_> = list
            .into_iter()
            .filter(|d| seen.insert(d.path.clone()))
            .collect();

        let missing = Mutex::new(Vec::new());
        in_parallel(&list, job, |item| {
            if !item.is_done(thorough)? {
                missing
                    .lock()
                    .unwrap_or_else(PoisonError::into_inner)
                    .push(item);
            }
            Ok(())
        })?;
        let mut missing = missing.into_inner().unwrap_or_else(PoisonError::into_inner);
        // Big ones first, so that none is left alone at the end.
        missing.sort_by_key(|d| std::cmp::Reverse(d.size));
        let sizes = missing.iter().map(|d| d.size.unwrap_or(0).max(1));
        if missing.is_empty() {
            return Ok(());
        }
        job.measure(Step::Downloading, sizes.sum());
        in_parallel(&missing, job, |item| self.fetch(item, job))?;
        job.step(Step::Finishing);
        Ok(())
    }

    fn fetch(&self, item: &Download, job: &Job) -> Result {
        if let Some(folder) = item.path.parent() {
            files::create_dir(folder)?;
        }
        let part = files::temporary(&item.path);
        let result = self.fetch_to(item, &part, job).and_then(|()| {
            if item
                .hash
                .as_ref()
                .is_some_and(|h| !h.matches(&part).unwrap_or(false))
            {
                return Err(Error::Corrupt(format!(
                    "{} is not the expected file",
                    item.url
                )));
            }
            if item.executable {
                files::make_executable(&part)?;
            }
            let moved = fs::rename(&part, &item.path).map_err(Error::disk(&item.path));
            // Another installation may have just put the same file there and be using it.
            moved.or_else(|err| {
                if item.is_done(true)? {
                    Ok(())
                } else {
                    Err(err)
                }
            })
        });
        if result.is_err() {
            let _ = fs::remove_file(&part);
        }
        result
    }

    fn fetch_to(&self, item: &Download, part: &Path, job: &Job) -> Result {
        let mut attempt = 0;
        loop {
            attempt += 1;
            let mut written = 0;
            match self.stream(&item.url, part, job, &mut written) {
                Ok(()) => return Ok(()),
                Err(Error::Cancelled) => return Err(Error::Cancelled),
                Err(err @ Error::Disk { .. }) => return Err(err),
                Err(err) => {
                    job.done.fetch_sub(written, Ordering::Relaxed);
                    let lost = matches!(&err, Error::Network { source, .. } if is_final(source));
                    if lost || attempt == ATTEMPTS {
                        return Err(err);
                    }
                    thread::sleep(Duration::from_millis(300 << attempt));
                }
            }
        }
    }

    fn stream(&self, url: &str, part: &Path, job: &Job, written: &mut u64) -> Result {
        let response = self.0.get(url).call().map_err(|e| Error::network(url, e))?;
        let mut body = response.into_body().into_reader();
        let mut file = fs::File::create(part).map_err(Error::disk(part))?;
        let mut buffer = vec![0; 64 << 10];
        loop {
            job.check()?;
            let n = body
                .read(&mut buffer)
                .map_err(|e| Error::network(url, e.into()))?;
            if n == 0 {
                return Ok(());
            }
            file.write_all(buffer.get(..n).unwrap_or_default())
                .map_err(Error::disk(part))?;
            *written += n as u64;
            job.done.fetch_add(n as u64, Ordering::Relaxed);
        }
    }
}

/// Whether asking again would give the same answer.
fn is_final(err: &ureq::Error) -> bool {
    matches!(err, ureq::Error::StatusCode(code) if (400..500).contains(code) && *code != 429 && *code != 408)
}

fn retry<T>(
    mut call: impl FnMut() -> std::result::Result<T, ureq::Error>,
) -> std::result::Result<T, ureq::Error> {
    let mut attempt = 0;
    loop {
        attempt += 1;
        match call() {
            Err(err) if attempt < ATTEMPTS && !is_final(&err) => {
                thread::sleep(Duration::from_millis(300 << attempt));
            }
            result => return result,
        }
    }
}

/// Runs `work` on every item with several threads. The first error stops the rest.
fn in_parallel<'a, T: Sync>(
    items: &'a [T],
    job: &Job,
    work: impl Fn(&'a T) -> Result + Sync,
) -> Result {
    let next = AtomicUsize::new(0);
    let failed = Mutex::new(None);
    thread::scope(|scope| {
        for _ in 0..WORKERS.min(items.len()) {
            scope.spawn(|| {
                while let Some(item) = items.get(next.fetch_add(1, Ordering::Relaxed)) {
                    if let Err(err) = job.check().and_then(|()| work(item)) {
                        next.store(items.len(), Ordering::Relaxed);
                        let mut failed = failed.lock().unwrap_or_else(PoisonError::into_inner);
                        failed.get_or_insert(err);
                        return;
                    }
                }
            });
        }
    });
    let failed = failed.into_inner().unwrap_or_else(PoisonError::into_inner);
    failed.map_or(Ok(()), Err)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::files::testing::TempFolder;

    #[test]
    fn progress_never_goes_back_or_reaches_100() {
        let job = Job::default();
        assert_eq!(job.percent(), None);
        job.total.store(200, Ordering::Relaxed);
        job.done.store(100, Ordering::Relaxed);
        assert_eq!(job.percent(), Some(50));
        job.total.store(400, Ordering::Relaxed);
        assert_eq!(job.percent(), Some(50));
        job.done.store(400, Ordering::Relaxed);
        assert_eq!(job.percent(), Some(99));
        // Another download starts again from nothing.
        job.measure(Step::Downloading, 5_500_000);
        job.done.store(2_000_001, Ordering::Relaxed);
        let progress = Progress {
            step: Step::Downloading,
            percent: Some(36),
            done_mb: 3,
            total_mb: 6,
        };
        assert_eq!(job.progress(), progress);
        job.step(Step::Opening);
        assert_eq!((job.progress().step, job.percent()), (Step::Opening, None));
    }

    #[test]
    fn a_file_counts_as_done_only_if_it_is_the_right_one() -> Result {
        let folder = TempFolder::new("net");
        let path = folder.0.join("abc");
        files::write(&path, b"abc")?;
        let sha1 = "a9993e364706816aba3e25717850c26c9cd0d89d";
        assert_eq!(sha1_of(&path)?, sha1);
        let check = |hash: &str, size| {
            let hash = Some(Hash::Sha1(hash.into()));
            Download::new("", path.clone(), hash, size).is_done(true)
        };
        assert!(check(sha1, Some(3))?);
        assert!(check(&sha1.to_uppercase(), None)?);
        assert!(!check(sha1, Some(4))?);
        assert!(!check("00", Some(3))?);
        Ok(())
    }

    #[test]
    fn the_first_error_stops_the_rest_and_a_cancelled_job_does_nothing() {
        let items: Vec<u32> = (0..100).collect();
        let job = Job::default();
        let result = in_parallel(&items, &job, |n| {
            if *n == 3 {
                Err(Error::NotOwned)
            } else {
                Ok(())
            }
        });
        assert!(matches!(result, Err(Error::NotOwned)));
        job.cancel();
        let result = in_parallel(&items, &job, |_| Ok(()));
        assert!(matches!(result, Err(Error::Cancelled)));
    }
}
