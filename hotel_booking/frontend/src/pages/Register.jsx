// src/pages/Register.jsx
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import './Register.css';

export default function Register() {
  const [formData, setFormData] = useState({
    userName: '',
    firstName: '',
    lastName: '',
    email: '',
    password: ''
  });

  const navigate = useNavigate();

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleRegister = async (e) => {
    e.preventDefault(); // 阻止刷新

    // 数据过滤：只保留有值的字段，空字符串直接不发给后端
    const payload = Object.fromEntries(
      Object.entries(formData).filter(([_, value]) => value.trim() !== '')
    );
    
    try {
        // 发送 POST 请求给后端
        const response = await axios.post('/api/user/register', payload);
        
        alert(response.data);

        // 跳转到登录页
        navigate('/login'); 
        
    } catch (error) {
        alert(error.response?.data?.message);
    }
  };

  return (
    <div className="register-page-container">
      <div className="reg-form-section">
        <div className="reg-container">
          <h1 className="reg-title">Create an Account</h1>

          <form onSubmit={handleRegister}>
            <div className="reg-input-group">
              <label>Username</label>
              <input type="text" name="userName" value={formData.userName} onChange={handleChange} placeholder="Enter a username" required />
            </div>

            <div style={{ display: 'flex', gap: '20px' }}>
              <div className="reg-input-group" style={{ flex: 1 }}>
                <label>First Name</label>
                <input type="text" name="firstName" value={formData.firstName} onChange={handleChange} placeholder="First name" />
              </div>
              <div className="reg-input-group" style={{ flex: 1 }}>
                <label>Last Name</label>
                <input type="text" name="lastName" value={formData.lastName} onChange={handleChange} placeholder="Last name" />
              </div>
            </div>

            <div className="reg-input-group">
              <label>Email</label>
              <input type="email" name="email" value={formData.email} onChange={handleChange} placeholder="Enter your email" required />
            </div>

            <div className="reg-input-group">
              <label>Password</label>
              <input type="password" name="password" value={formData.password} onChange={handleChange} placeholder="Enter a strong password" required />
            </div>

            <button type="submit" className="reg-btn-submit">Register</button>
          </form>

          <div className="reg-login-link">
            Already have an account? <Link to="/login">Sign In</Link>
          </div>
        </div>
      </div>
    </div>
  );
}