// SPDX-License-Identifier: GPL-3.0-only
import { useRef, useState, type FormEvent } from 'react';
import { act, type Account, type Accounts, type Action, type ActionError } from './backend';
import { useI18n } from './i18n';
import { CheckIcon, ChevronIcon, PlusIcon, RemoveIcon, UserIcon } from './icons';

/** The face of the account's skin. */
const Face = ({ account }: { account: Account }) => (
  <img className="face" src={account.face ?? '/default-face.svg'} alt="" />
);

/** The account in use and, above it, a menu to change, add and remove accounts. */
export function AccountSwitcher({ accounts }: { accounts: Accounts }) {
  const { t } = useI18n();
  const [adding, setAdding] = useState(false);
  const [name, setName] = useState('');
  const [error, setError] = useState<ActionError | null>(null);
  const menu = useRef<HTMLDivElement>(null);
  const active = accounts.list.find((a) => a.id === accounts.active);

  const run = async (action: Action) => {
    try {
      await act(action);
      setError(null);
      setAdding(false);
      setName('');
      // What was clicked may be gone; keep the keyboard inside the menu.
      menu.current?.focus();
    } catch (reason) {
      setError(reason as ActionError);
    }
  };
  const addOffline = (event: FormEvent) => {
    event.preventDefault();
    void run({ type: 'addOffline', name });
  };

  const row = (account: Account) => (
    <li key={account.id} className="account">
      <button
        className="account-main"
        aria-current={account === active}
        onClick={() => void run({ type: 'selectAccount', id: account.id })}
      >
        <Face account={account} />
        <span className="account-name">{account.name}</span>
        <span className="muted">{t(`account.${account.kind}`)}</span>
        {account === active && <CheckIcon />}
      </button>
      <button
        className="account-remove"
        aria-label={t('account.remove', { name: account.name })}
        onClick={() => void run({ type: 'removeAccount', id: account.id })}
      >
        <RemoveIcon />
      </button>
    </li>
  );

  return (
    <>
      <button className="text-button" popoverTarget="accounts">
        {active ? <Face account={active} /> : <UserIcon />}
        <span className="account-name">{active?.name ?? t('account.signIn')}</span>
        <ChevronIcon />
      </button>
      <div
        ref={menu}
        id="accounts"
        tabIndex={-1}
        popover="auto"
        className="accounts"
        role="group"
        aria-label={t('account.title')}
        onToggle={() => {
          setAdding(false);
          setError(null);
        }}
      >
        {accounts.list.length > 0 && <ul className="account-list">{accounts.list.map(row)}</ul>}
        <button className="account-add" onClick={() => void run({ type: 'addPremium' })}>
          <PlusIcon />
          {t('account.addPremium')}
        </button>
        {adding ? (
          <form className="account-form" onSubmit={addOffline}>
            <input
              autoFocus
              value={name}
              maxLength={16}
              placeholder={t('account.name')}
              aria-label={t('account.name')}
              aria-invalid={error !== null}
              autoComplete="off"
              spellCheck={false}
              onChange={(e) => {
                setName(e.target.value);
                setError(null);
              }}
            />
            <button className="play">{t('account.add')}</button>
          </form>
        ) : (
          <button className="account-add" disabled={!accounts.canAddOffline} onClick={() => setAdding(true)}>
            <PlusIcon />
            {t('account.addOffline')}
          </button>
        )}
        {error ? (
          <p className="account-help bad" role="alert">
            {t(`error.${error}`)}
          </p>
        ) : (
          !accounts.canAddOffline && <p className="account-help muted">{t('error.needsPremium')}</p>
        )}
      </div>
    </>
  );
}
