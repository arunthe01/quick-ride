interface Props {
  userName: string;
  userRole: string;
  apiOk?: boolean;
  onLogout?: () => void;
  children: React.ReactNode;
}

export function AppShell({ userName, userRole, apiOk = true, onLogout, children }: Props) {
  const firstName = userName.split(" ")[0];

  return (
    <div className="qr-app">
      <header className="qr-header">
        <div className="qr-header-inner">
          <div className="qr-brand">
            <span className="qr-logo">Q</span>
            <div>
              <h1>QuickRide</h1>
              <p>
                Hi, {firstName} · {userRole}
              </p>
            </div>
          </div>

          <div className="qr-header-actions">
            {!apiOk && <span className="qr-offline">Offline</span>}
            {onLogout && (
              <button type="button" className="qr-link-btn" onClick={onLogout}>
                Sign out
              </button>
            )}
          </div>
        </div>
      </header>

      <main className="qr-main">{children}</main>
    </div>
  );
}
