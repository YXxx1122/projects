// src/components/AdminNavbar.jsx
import { NavLink, useNavigate } from 'react-router-dom';
import './AdminNavbar.css';

export default function AdminNavbar() {
  const navigate = useNavigate();
  const adminToken = localStorage.getItem('adminToken');
  const adminName = localStorage.getItem('adminName') || 'Admin';

  const getNavLinkClass = ({ isActive }) => (isActive ? 'active' : '');

  const handleLogout = () => {
    localStorage.removeItem('adminToken');
    localStorage.removeItem('adminName');
    alert('Admin logged out.');
    navigate('/admin/login');
  };

  return (
    <nav className="admin-navbar">
      <NavLink to="/admin" className="admin-logo">
        Garden Hotel <span>ADMIN</span>
      </NavLink>

      <ul className="admin-nav-links">
        <li><NavLink to="/admin" end className={getNavLinkClass}>Home</NavLink></li>
        <li><NavLink to="/admin/bookings" className={getNavLinkClass}>Bookings</NavLink></li>
        <li><NavLink to="/admin/room-types" className={getNavLinkClass}>Room Types</NavLink></li>
        <li><NavLink to="/admin/rooms" className={getNavLinkClass}>Rooms</NavLink></li>
        <li><NavLink to="/admin/documents" className={getNavLinkClass}>Documents</NavLink></li>
        
        {/* 👇 核心判断逻辑 */}
        {adminToken ? (
          <>
            <li><span className="admin-username">{adminName}</span></li>
            <li><button onClick={handleLogout} className="admin-logout-btn">Logout</button></li>
          </>
        ) : (
          <li><NavLink to="/admin/login" className={getNavLinkClass}>Sign In</NavLink></li>
        )}
      </ul>
    </nav>
  );
}