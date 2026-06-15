import { Navigate, Route, Routes } from "react-router-dom";
import DriverApp from "@/features/driver/DriverApp";
import RiderApp from "@/features/rider/RiderApp";
import "@/shared/styles/app.css";

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/rider" replace />} />
      <Route path="/rider" element={<RiderApp />} />
      <Route path="/driver" element={<DriverApp />} />
    </Routes>
  );
}
