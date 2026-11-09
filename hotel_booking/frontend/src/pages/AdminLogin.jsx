import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import './Login.css';

export default function AdminLogin() {
  const [formData, setFormData] = useState({
    username: '',
    password: ''
  });

  const navigate = useNavigate();

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleLogin = async (e) => {
    e.preventDefault();

    const payload = {
      username: formData.username, 
      password: formData.password
    };

    try {
      const response = await axios.post('/api/admin/login', payload);
      
      // 👇 关键修改 1：存为 adminToken
      localStorage.setItem('adminToken', response.data.token);
      // 👇 关键修改 2：把管理员账号存起来，供 AdminNavbar 显示
      localStorage.setItem('adminName', formData.username);
      
      alert(response.data?.message || 'Admin Login Successful');
      
      // 跳转到管理员首页
      navigate('/admin');
      
    } catch (error) {
      alert(error.response?.data?.message || 'Login failed');
    }
  };

  return (
    <div className="login-page-container">
      <div className="login-form-section">
        <div className="login-container">
          {/* 加个 ADMIN 标识，显得专业 */}
          <h1 className="login-title">Admin Portal</h1>

          <form onSubmit={handleLogin}>
            <div className="login-input-group">
              <label>Username</label>
              <input 
                type="text" 
                name="username" 
                value={formData.username} 
                onChange={handleChange} 
                placeholder="Enter admin username"
                required 
              />
            </div>

            <div className="login-input-group">
              <label>Password</label>
              <input 
                type="password" 
                name="password" 
                value={formData.password} 
                onChange={handleChange} 
                placeholder="Enter password" 
                required 
              />
            </div>

            <button type="submit" className="btn-submit">Sign In</button>
          </form>
        </div>
      </div>
    </div>
  );
}