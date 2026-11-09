// src/pages/AdminHome.jsx
import './AdminHome.css';

export default function AdminHome() {
  return (
    <>
      <section className="admin-hero-section">
        <div className="admin-hero-text">
          <h1>Garden Hotel Administrator Portal.</h1>
          <p>
            Manage operations with precision and excellence. Sign in to access the core management system where you can monitor real-time bookings, adjust room inventory, and oversee room type availability to ensure seamless hotel operations.
          </p>
        </div>

        <div className="admin-hero-image">
          <img src="/AdminHome.jpg" alt="Admin Dashboard" />
        </div>
      </section>
    </>
  );
}