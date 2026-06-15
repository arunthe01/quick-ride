import { Navigate, Route, Routes } from "react-router-dom";
import DriverLogin from "@/features/auth/DriverLogin";
import RiderLogin from "@/features/auth/RiderLogin";
import DriverApp from "@/features/driver/DriverApp";
import RiderApp from "@/features/rider/RiderApp";
import { ProtectedRoute } from "@/shared/auth/ProtectedRoute";
import "@/shared/styles/app.css";

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/rider" replace />} />
      <Route path="/rider/login" element={<RiderLogin />} />
      <Route path="/driver/login" element={<DriverLogin />} />
      <Route
        path="/rider"
        element={
          <ProtectedRoute role="RIDER">
            <RiderApp />
          </ProtectedRoute>
        }
      />
      <Route
        path="/driver"
        element={
          <ProtectedRoute role="DRIVER">
            <DriverApp />
          </ProtectedRoute>
        }
      />
    </Routes>
  );
}
