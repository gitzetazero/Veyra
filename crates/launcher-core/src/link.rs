// SPDX-License-Identifier: GPL-3.0-only
//! The conversation between the launcher and the VEYRA client while it is open, so that both have the same accounts,
//! skins and language. It never leaves this computer, and only the game that the launcher has started can take part.
//!
//! Each message is a line of JSON.

use std::{
    io::{BufRead, BufReader, ErrorKind, Read, Write},
    net::{Ipv4Addr, Shutdown, TcpListener, TcpStream},
    sync::{
        atomic::{AtomicBool, Ordering},
        mpsc::Sender,
    },
    thread,
    time::Duration,
};

use serde::{Deserialize, Serialize};

use crate::{
    accounts::Accounts,
    error::{Error, Result},
    wardrobe::{Change, Look, Wardrobe},
};

/// More than any message has.
const LONGEST: u64 = 64 << 10;

/// What the client says. What has a `number` gets an answer with the same one.
#[derive(Deserialize)]
#[serde(
    tag = "type",
    rename_all = "camelCase",
    rename_all_fields = "camelCase"
)]
pub enum Ask {
    /// Always the first one.
    Hello {
        secret: String,
    },
    /// The player has chosen a language in the game.
    Language {
        code: String,
    },
    SelectAccount {
        number: u32,
        id: String,
    },
    AddAccount {
        number: u32,
    },
    CancelAccount,
    Wardrobe {
        number: u32,
    },
    Wear {
        number: u32,
        change: Change,
    },
    FindSkin {
        number: u32,
        name: String,
    },
}

#[derive(Serialize)]
#[serde(
    tag = "type",
    rename_all = "camelCase",
    rename_all_fields = "camelCase"
)]
pub enum Say<'a> {
    Language {
        code: &'a str,
    },
    /// Sent again after every change.
    Accounts {
        accounts: &'a Accounts,
        /// The code to type on Microsoft's page, while someone is signing in.
        code: Option<&'a str>,
        problem: Option<&'a str>,
    },
    /// Who plays from now on. Without a `token` it is an offline account.
    Enter {
        id: &'a str,
        name: &'a str,
        token: &'a str,
    },
    Answer {
        number: u32,
        #[serde(skip_serializing_if = "Option::is_none")]
        problem: Option<&'static str>,
        #[serde(skip_serializing_if = "Option::is_none")]
        wardrobe: Option<&'a Wardrobe>,
        #[serde(skip_serializing_if = "Option::is_none")]
        look: Option<&'a Look>,
    },
}

/// Waits for the client that has just been started.
pub struct Door {
    listener: TcpListener,
    port: u16,
    secret: String,
}

impl Door {
    pub fn open() -> Result<Self> {
        let failed = |err| Error::Process("link".into(), format!("{err}"));
        let listener = TcpListener::bind((Ipv4Addr::LOCALHOST, 0)).map_err(failed)?;
        listener.set_nonblocking(true).map_err(failed)?;
        Ok(Self {
            port: listener.local_addr().map_err(failed)?.port(),
            listener,
            secret: crate::client::secret()?,
        })
    }

    /// What the client needs to find it. Tell it only to the client.
    pub fn address(&self) -> String {
        format!("{} {}", self.port, self.secret)
    }

    /// The client, once it has said the secret. `None` if it closes before.
    pub fn wait(&self, closed: &AtomicBool) -> Option<BufReader<TcpStream>> {
        while !closed.load(Ordering::Relaxed) {
            match self.listener.accept() {
                Ok((stream, _)) => {
                    if let Some(client) = self.greet(stream) {
                        return Some(client);
                    }
                }
                Err(err) if err.kind() == ErrorKind::WouldBlock => {
                    thread::sleep(Duration::from_millis(100));
                }
                Err(err) => {
                    eprintln!("the client cannot come in: {err}");
                    return None;
                }
            }
        }
        None
    }

    fn greet(&self, stream: TcpStream) -> Option<BufReader<TcpStream>> {
        stream.set_nonblocking(false).ok()?;
        stream.set_nodelay(true).ok()?;
        stream
            .set_write_timeout(Some(Duration::from_secs(5)))
            .ok()?;
        // Anybody else is not waited for.
        stream.set_read_timeout(Some(Duration::from_secs(2))).ok()?;
        let mut client = BufReader::new(stream);
        match hear(&mut client)? {
            Ask::Hello { secret } if secret == self.secret => {}
            _ => return None,
        }
        client.get_ref().set_read_timeout(None).ok()?;
        Some(client)
    }
}

/// The next thing that the client says. `None` once it has closed.
pub fn hear(client: &mut BufReader<TcpStream>) -> Option<Ask> {
    loop {
        let mut line = String::new();
        let read = client.by_ref().take(LONGEST).read_line(&mut line);
        if read.ok()? == 0 || !line.ends_with('\n') {
            return None;
        }
        match serde_json::from_str(&line) {
            Ok(ask) => return Some(ask),
            // The line may have a secret, so it is not shown.
            Err(err) => eprintln!("the client said something strange: {err}"),
        }
    }
}

/// The client that is open.
pub struct Client {
    stream: TcpStream,
    /// The last accounts and language that it knows.
    accounts: String,
    language: Option<String>,
    /// The account that plays.
    playing: Option<String>,
    /// Asks for the client to be told who plays now, which may have to wait for Microsoft.
    enter: Sender<()>,
}

impl Client {
    pub fn new(
        stream: TcpStream,
        language: Option<String>,
        playing: String,
        enter: Sender<()>,
    ) -> Self {
        Self {
            stream,
            accounts: String::new(),
            language,
            playing: Some(playing),
            enter,
        }
    }

    /// If it cannot be said the game is closing, and nobody needs to know it.
    pub fn say(&mut self, what: &Say<'_>) {
        if let Ok(line) = serde_json::to_string(what) {
            self.line(&line);
        }
    }

    fn line(&mut self, line: &str) {
        let _ = self.stream.write_all(format!("{line}\n").as_bytes());
    }

    /// Tells what has changed since the last time.
    pub fn follow(
        &mut self,
        accounts: &Accounts,
        code: Option<&str>,
        problem: Option<&str>,
        language: Option<&str>,
    ) {
        let active = accounts.active().map(|account| account.id.clone());
        let say = Say::Accounts {
            accounts,
            code,
            problem,
        };
        if let Ok(line) = serde_json::to_string(&say)
            && line != self.accounts
        {
            self.line(&line);
            self.accounts = line;
        }
        if let Some(code) = language
            && self.language.as_deref() != Some(code)
        {
            self.say(&Say::Language { code });
            self.language = Some(code.into());
        }
        if active.is_some() && active != self.playing {
            self.playing = active;
            // Without anybody to do it, the game is closing.
            let _ = self.enter.send(());
        }
    }

    /// The client already has this language.
    pub fn speaks(&mut self, code: &str) {
        self.language = Some(code.into());
    }

    pub fn close(&self) {
        // It may be closed already.
        let _ = self.stream.shutdown(Shutdown::Both);
    }
}
