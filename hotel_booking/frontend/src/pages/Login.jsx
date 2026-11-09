import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import axios from 'axios';
import './Login.css';

export default function Login() {
  // 登录方式：'username' 或 'email'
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

    // 构造发送给后端的 payload
    const payload = {
      username: formData.username, 
      password: formData.password
    };

    try {
      const response = await axios.post('/api/user/login', payload);
      
      // 保存 token
      localStorage.setItem('token', response.data.token);
      // 保存用户名
      localStorage.setItem('userName', formData.username);
      alert(response.data?.message);
      
      // 跳转到首页
      navigate('/');
      
    } catch (error) {
      alert(error.response?.data?.message);
    }
  };

  return (
    <div className="login-page-container">
      <div className="login-form-section">
        <div className="login-container">
          <h1 className="login-title">Welcome Back</h1>

          <form onSubmit={handleLogin}>
            <div className="login-input-group">
              <label>Username</label>
              <input 
                type="text" 
                name="username" 
                value={formData.username} 
                onChange={handleChange} 
                placeholder="Enter your username"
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
                placeholder="Enter your password" 
                required 
              />
            </div>

            <button type="submit" className="btn-submit">Sign In</button>
          </form>

          <div className="register-link">
            Don't have an account? <Link to="/register">Register Now</Link>
          </div>
        </div>
      </div>
    </div>
  );
}