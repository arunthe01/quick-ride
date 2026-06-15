import { FormEvent, useState } from "react";
import { Link, Navigate, useLocation } from "react-router-dom";
import { useAuth } from "@/shared/auth/AuthContext";

export default function DriverLogin() {
  const { session, login } = useAuth("DRIVER");
  const location = useLocation();
  const [email, setEmail] = useState("bob@quickride.com");
  const [password, setPassword] = useState("demo123");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const from = (location.state as { from?: string } | null)?.from ?? "/driver";

  if (session?.role === "DRIVER") {
    return <Navigate to={from} replace />;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      await login(email, password);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Login failed");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="qr-login-page">
      <div className="qr-login-card">
        <div className="qr-brand qr-login-brand">
          <span className="qr-logo">Q</span>
          <div>
            <h1>Driver sign in</h1>
            <p>Accept offers and manage trips</p>
          </div>
        </div>

        <form className="qr-login-form" onSubmit={onSubmit}>
          <label className="qr-field">
            Email
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="username"
              required
            />
          </label>

          <label className="qr-field">
            Password
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>

          {error && <p className="qr-error">{error}</p>}

          <button type="submit" className="qr-btn qr-btn-primary" disabled={loading}>
            {loading ? "Signing in…" : "Sign in"}
          </button>
        </form>

        <p className="qr-login-hint">
          Demo: <code>bob@quickride.com</code>, <code>carol@quickride.com</code>, or{" "}
          <code>dave@quickride.com</code> — password <code>demo123</code>
        </p>

        <p className="qr-login-switch">
          Need a ride? <Link to="/rider/login">Rider sign in</Link>
        </p>
      </div>
    </div>
  );
}
