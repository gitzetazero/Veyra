// SPDX-License-Identifier: GPL-3.0-only
import { useRef, useState, type FormEvent } from 'react';
import { act, type Account, type Accounts, type Action, type Problem } from './backend';
import { useI18n } from './i18n';
import { CheckIcon, ChevronIcon, PlusIcon, RemoveIcon, UserIcon } from './icons';

export const ACCOUNTS_MENU = 'accounts';

/** The face of the account's skin. */
const Face = ({ account }: { account: Account }) => (
  <img className="face" src={account.face ?? '/default-face.svg'} alt="" />
);

interface Props {
  accounts: Accounts;
  /** The code to type on Microsoft's page, while signing in. */
  code?: string | null;
  /** Why the last sign-in failed. */
  problem?: Problem | null;
  /** They are Horizon's accounts. All of them are Premium, and its page shows the code and the problems. */
  horizon?: boolean;
  disabled?: boolean;
}

/** The account in use and, above it, a menu to change, add and remove accounts. */
export function AccountSwitcher({ accounts, code = null, problem = null, horizon = false, disabled }: Props) {
  const { t } = useI18n();
  const [adding, setAdding] = useState(false);
  const [name, setName] = useState('');
  const [refused, setRefused] = useState<Problem | null>(null);
  const menu = useRef<HTMLDivElement>(null);
  const active = accounts.list.find((a) => a.id === accounts.active);
  const error = refused ?? problem;

  const run = async (action: Action) => {
    try {
      await act(action);
      setRefused(null);
      setAdding(false);
      setName('');
      // What was clicked may be gone; keep the keyboard inside the menu.
      menu.current?.focus();
    } catch (reason) {
      setRefused(reason as Problem);
    }
  };
  const addPremium = () => {
    if (horizon) menu.current?.hidePopover();
    void run({ type: horizon ? 'addHorizonAccount' : 'addPremium' });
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
        onClick={() => void run({ type: horizon ? 'selectHorizonAccount' : 'selectAccount', id: account.id })}
      >
        <Face account={account} />
        <span className="account-name">{account.name}</span>
        <span className="muted">{t(`account.${account.kind}`)}</span>
        {account === active && <CheckIcon />}
      </button>
      <button
        className="account-remove"
        aria-label={t('account.remove', { name: account.name })}
        onClick={() => void run({ type: horizon ? 'removeHorizonAccount' : 'removeAccount', id: account.id })}
      >
        <RemoveIcon />
      </button>
    </li>
  );

  return (
    <>
      <button className="text-button" popoverTarget={ACCOUNTS_MENU} disabled={disabled}>
        {active ? <Face account={active} /> : <UserIcon />}
        <span className="account-name">{active?.name ?? t('account.signIn')}</span>
        <ChevronIcon />
      </button>
      <div
        ref={menu}
        id={ACCOUNTS_MENU}
        tabIndex={-1}
        popover="auto"
        className="accounts"
        role="group"
        aria-label={t(horizon ? 'horizon.accounts' : 'account.title')}
        onToggle={() => {
          setAdding(false);
          setRefused(null);
        }}
      >
        {horizon && <p className="account-help muted">{t('horizon.accountsHelp')}</p>}
        {accounts.list.length > 0 && <ul className="account-list">{accounts.list.map(row)}</ul>}
        {code ? (
          <div className="sign-in" role="status">
            <p className="muted">{t('account.code')}</p>
            <strong className="sign-in-code">{code}</strong>
            <div className="sign-in-actions">
              <button className="row-action" onClick={() => void navigator.clipboard.writeText(code)}>
                {t('account.copy')}
              </button>
              <button className="row-action" onClick={() => void run({ type: 'cancelPremium' })}>
                {t('common.cancel')}
              </button>
            </div>
          </div>
        ) : (
          <button className="account-add" onClick={addPremium}>
            <PlusIcon />
            {t('account.addPremium')}
          </button>
        )}
        {horizon ? null : adding ? (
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
                setRefused(null);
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
          !horizon &&
          !accounts.canAddOffline && <p className="account-help muted">{t('error.needsPremium')}</p>
        )}
      </div>
    </>
  );
}
