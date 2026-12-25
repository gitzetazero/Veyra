// SPDX-License-Identifier: GPL-3.0-only
//! The player's accounts and which one is in use.
//!
//! Offline accounts can only be added by someone who has signed in with a Microsoft account that owns Minecraft.

use serde::{Deserialize, Serialize, Serializer, ser::SerializeStruct};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum AccountKind {
    /// Microsoft account that owns Minecraft. Ownership is checked while signing in.
    Premium,
    /// Only a name. Works in single player and on servers that do not check accounts.
    Offline,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Account {
    pub id: String,
    pub name: String,
    pub kind: AccountKind,
    /// Address of the image with the face of its skin. Offline accounts have no skin of their own.
    pub face: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum AccountError {
    #[error("offline accounts need a Premium account first")]
    NeedsPremium,
    #[error("player names have 3 to 16 letters, digits or underscores")]
    InvalidName,
    #[error("there is already an offline account with that name")]
    NameTaken,
    #[error("there is no such account")]
    Unknown,
}

/// Accounts in the order they were added. One is always in use, unless there are none.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Accounts {
    list: Vec<Account>,
    active: usize,
}

impl Accounts {
    /// The saved accounts. An unknown `active` one falls back to the first.
    pub fn new(list: Vec<Account>, active: Option<&str>) -> Self {
        let active = list.iter().position(|a| Some(a.id.as_str()) == active);
        Self {
            list,
            active: active.unwrap_or(0),
        }
    }

    pub fn list(&self) -> &[Account] {
        &self.list
    }

    pub fn active(&self) -> Option<&Account> {
        self.list.get(self.active)
    }

    pub fn can_add_offline(&self) -> bool {
        self.list.iter().any(|a| a.kind == AccountKind::Premium)
    }

    /// Adds the account that has just signed in and starts using it. Signing in again refreshes its name
    /// and face.
    pub fn add_premium(&mut self, id: &str, name: &str, face: Option<String>) {
        let account = Account {
            id: id.into(),
            name: name.into(),
            kind: AccountKind::Premium,
            face,
        };
        self.active = match self.position(id) {
            Some(index) => index,
            None => self.list.len(),
        };
        match self.list.get_mut(self.active) {
            Some(known) => *known = account,
            None => self.list.push(account),
        }
    }

    /// Adds an offline account and starts using it.
    pub fn add_offline(&mut self, name: &str) -> Result<(), AccountError> {
        if !self.can_add_offline() {
            return Err(AccountError::NeedsPremium);
        }
        let allowed = |c: char| c.is_ascii_alphanumeric() || c == '_';
        if !(3..=16).contains(&name.len()) || !name.chars().all(allowed) {
            return Err(AccountError::InvalidName);
        }
        // Worlds tell offline players apart by their exact name, but two that differ only in case are confusing.
        let id = format!("offline:{}", name.to_ascii_lowercase());
        if self.position(&id).is_some() {
            return Err(AccountError::NameTaken);
        }
        self.active = self.list.len();
        self.list.push(Account {
            id,
            name: name.into(),
            kind: AccountKind::Offline,
            face: None,
        });
        Ok(())
    }

    /// Changes the face of an account that has another skin now. It is fine if the account is gone.
    pub fn set_face(&mut self, id: &str, face: Option<String>) {
        if let Some(account) = self.list.iter_mut().find(|a| a.id == id) {
            account.face = face;
        }
    }

    pub fn select(&mut self, id: &str) -> Result<(), AccountError> {
        self.active = self.position(id).ok_or(AccountError::Unknown)?;
        Ok(())
    }

    /// Removes an account. If it was in use, the first one left takes its place.
    pub fn remove(&mut self, id: &str) -> Result<(), AccountError> {
        let index = self.position(id).ok_or(AccountError::Unknown)?;
        self.list.remove(index);
        if index == self.active {
            self.active = 0;
        } else if index < self.active {
            self.active -= 1;
        }
        Ok(())
    }

    fn position(&self, id: &str) -> Option<usize> {
        self.list.iter().position(|a| a.id == id)
    }
}

impl Serialize for Accounts {
    fn serialize<S: Serializer>(&self, serializer: S) -> Result<S::Ok, S::Error> {
        let mut fields = serializer.serialize_struct("Accounts", 3)?;
        fields.serialize_field("list", &self.list)?;
        fields.serialize_field("active", &self.active().map(|a| &a.id))?;
        fields.serialize_field("canAddOffline", &self.can_add_offline())?;
        fields.end()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn active(accounts: &Accounts) -> Option<&str> {
        accounts.active().map(|a| a.name.as_str())
    }

    #[test]
    fn offline_accounts_need_a_premium_one_first() {
        let mut accounts = Accounts::default();
        assert_eq!(
            accounts.add_offline("Steve"),
            Err(AccountError::NeedsPremium)
        );
        assert_eq!(accounts, Accounts::default());
        accounts.add_premium("1", "Alex", None);
        assert_eq!(accounts.add_offline("Steve"), Ok(()));
        assert_eq!(active(&accounts), Some("Steve"));
    }

    #[test]
    fn without_the_premium_account_no_more_offline_ones_are_added() {
        let mut accounts = Accounts::default();
        accounts.add_premium("1", "Alex", None);
        assert_eq!(accounts.add_offline("Steve"), Ok(()));
        assert_eq!(accounts.remove("1"), Ok(()));
        assert_eq!(
            accounts.add_offline("Other"),
            Err(AccountError::NeedsPremium)
        );
        assert_eq!(active(&accounts), Some("Steve"));
    }

    #[test]
    fn signing_in_again_keeps_one_account_with_the_new_name() {
        let mut accounts = Accounts::default();
        accounts.add_premium("1", "Alex", None);
        accounts.add_premium("2", "Sam", None);
        accounts.add_premium("1", "Alexa", Some("new".into()));
        let names: Vec<_> = accounts.list().iter().map(|a| a.name.as_str()).collect();
        assert_eq!(names, ["Alexa", "Sam"]);
        assert_eq!(active(&accounts), Some("Alexa"));
        let face = accounts.active().and_then(|a| a.face.as_deref());
        assert_eq!(face, Some("new"));
    }

    #[test]
    fn checks_offline_names() {
        let mut accounts = Accounts::default();
        accounts.add_premium("1", "Alex", None);
        for bad in [
            "",
            "ab",
            "seventeen_letters",
            "with space",
            "ñandú",
            "a\nb",
            "a:b",
        ] {
            assert_eq!(
                accounts.add_offline(bad),
                Err(AccountError::InvalidName),
                "{bad:?}"
            );
        }
        assert_eq!(accounts.add_offline("Steve_01"), Ok(()));
        assert_eq!(
            accounts.add_offline("steve_01"),
            Err(AccountError::NameTaken)
        );
        // The same name as a Premium account is fine: they are different players.
        assert_eq!(accounts.add_offline("Alex"), Ok(()));
    }

    #[test]
    fn removing_keeps_the_right_account_in_use() {
        let mut accounts = Accounts::default();
        for (id, name) in [("1", "One"), ("2", "Two"), ("3", "Three")] {
            accounts.add_premium(id, name, None);
        }
        assert_eq!(accounts.select("2"), Ok(()));
        assert_eq!(accounts.remove("1"), Ok(()));
        assert_eq!(active(&accounts), Some("Two"));
        assert_eq!(accounts.remove("2"), Ok(()));
        assert_eq!(active(&accounts), Some("Three"));
        assert_eq!(accounts.remove("3"), Ok(()));
        assert_eq!(active(&accounts), None);
        assert_eq!(accounts.select("3"), Err(AccountError::Unknown));
    }
}
