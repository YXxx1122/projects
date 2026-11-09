// src/components/Navbar.jsx
import { NavLink, useNavigate } from 'react-router-dom';
import './Navbar.css';

export default function Navbar() {
  const navigate = useNavigate();
  
  // 实时读取本地存储（这样点击 Logout 后，状态更新能触发组件重新渲染）
  const token = localStorage.getItem('token');
  // 假设你在登录成功时存了 username，取不到就显示 Guest
  const username = localStorage.getItem('userName') || 'Guest'; 

  const getNavLinkClass = ({ isActive }) => (isActive ? 'active' : '');

  const handleLogout = () => {
    // 1. 清除 token 和用户信息
    localStorage.removeItem('token');
    localStorage.removeItem('userName');
    // 2. 提示并跳转回首页
    alert('Logged out successfully.');
    navigate('/');
    // 3. 如果用的是通过 window.location.href = '/' 也可以，能强制刷新页面
  };

  return (
    <nav className="navbar">
      <NavLink to="/" className="logo" style={{ textDecoration: 'none' }}>
        Garden Hotel
      </NavLink>

      <ul className="nav-links">
        <li><NavLink to="/" className={getNavLinkClass}>Home</NavLink></li>
        <li><NavLink to="/rooms" className={getNavLinkClass}>Rooms</NavLink></li>
        <li><NavLink to="/my-bookings" className={getNavLinkClass}>My Bookings</NavLink></li>
        
        {/* 👇 核心判断逻辑 */}
        {token ? (
          <>
            <li>
              <span className="nav-username">{username}</span>
            </li>
            <li>
              <button onClick={handleLogout} className="nav-logout-btn">
                Logout
              </button>
            </li>
          </>
        ) : (
          <>
            <li><NavLink to="/login" className={getNavLinkClass}>Sign In</NavLink></li>
            <li><NavLink to="/register" className={getNavLinkClass}>Sign Up</NavLink></li>
          </>
        )}
      </ul>
    </nav>
  );
}