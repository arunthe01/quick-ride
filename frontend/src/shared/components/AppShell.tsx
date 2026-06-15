import { Link, useLocation } from "react-router-dom";

interface Props {
  userName: string;
  userRole: string;
  apiOk?: boolean;
  children: React.ReactNode;
}

export function AppShell({ userName, userRole, apiOk = true, children }: Props) {
  const { pathname } = useLocation();
  const firstName = userName.split(" ")[0];

  return (
    <div className="qr-app">
      <header className="qr-header">
        <div className="qr-brand">
          <span className="qr-logo">Q</span>
          <div>
            <h1>QuickRide</h1>
            <p>
              Hi, {firstName} · {userRole}
            </p>
          </div>
        </div>
        {!apiOk && <span className="qr-offline">Offline</span>}
      </header>

      <nav className="qr-nav" aria-label="App mode">
        <Link to="/rider" className={pathname === "/rider" ? "active" : ""}>
          Rider
        </Link>
        <Link to="/driver" className={pathname === "/driver" ? "active" : ""}>
          Driver
        </Link>
      </nav>

      <main className="qr-main">{children}</main>
    </div>
  );
}
