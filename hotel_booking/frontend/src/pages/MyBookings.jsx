// src/pages/MyBookings.jsx
import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './MyBookings.css';

export default function MyBookings() {
  const [bookings, setBookings] = useState([]);
  const [filter, setFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  // 把获取订单的方法抽出来，方便取消成功后刷新列表
  const fetchMyBookings = async () => {
    const token = localStorage.getItem('token');
    if (!token) {
      alert('Please sign in to view your bookings.');
      navigate('/login');
    } else {
      try {
        const response = await axiosClient.get('/api/user/my_bookings');
        // 如果你的 axiosClient 拦截器返回的是 response.data，这里就写 setBookings(response)
        setBookings(response.data);
      } catch (error) {
        alert(error.response?.data?.message);
      } finally {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    fetchMyBookings();
  }, []);

  // 👇 新增：处理取消订单
  const handleCancelBooking = async (bookingId) => {
    // 1. 弹窗确认，防止误触
    const isConfirm = window.confirm('Are you sure you want to cancel this booking?');
    if (!isConfirm) return;

    try {
      // 2. 发送 PUT 请求（注意替换路径变量）
      await axiosClient.put(`/api/user/cancel_booking/${bookingId}`);
      
      // 3. 提示成功，并重新拉取订单列表刷新页面
      alert('Booking cancelled successfully.');
      fetchMyBookings(); 
      
    } catch (error) {
      alert(error.response?.data?.message);
    }
  };

  const filteredBookings = bookings.filter(booking => {
    if (filter === 'ALL') return true;
    return booking.status === filter;
  });

  const getStatusClass = (status) => {
    switch (status) {
      case 'PENDING': return 'status-pending';
      case 'CHECKED_IN': return 'status-checked-in';
      case 'COMPLETED': return 'status-completed';
      case 'CANCELLED': return 'status-cancelled';
      default: return '';
    }
  };

  const formatDate = (dateString) => {
    if (!dateString) return '';
    return dateString.split('T')[0]; 
  };

  if (loading) return <div style={{ textAlign: 'center', marginTop: '100px' }}>Loading...</div>;

  return (
    <div className="container">
      <h1 className="page-title">My Bookings</h1>

      <div className="tabs">
        {['ALL', 'PENDING', 'CHECKED_IN', 'COMPLETED', 'CANCELLED'].map(status => (
          <button
            key={status}
            className={`tab-btn ${filter === status ? 'active' : ''}`}
            onClick={() => setFilter(status)}
          >
            {status === 'ALL' ? 'All Orders' : 
             status === 'PENDING' ? 'PENDING' : 
             status === 'CHECKED_IN' ? 'Checked-in' : 
             status === 'COMPLETED' ? 'Completed' : 'Cancelled'}
          </button>
        ))}
      </div>

      <div id="orders-container">
        {filteredBookings.length === 0 ? (
          <div className="empty-state">No bookings found.</div>
        ) : (
          filteredBookings.map((booking) => (
            <div className="order-card" key={booking.id}>
              <div className="order-content">
                <div className="order-header">
                  <div>
                    <h3 className="order-room-title">{booking.roomTypeSnapshot}</h3>
                    <div className="order-id">Order ID: {booking.id}</div>
                  </div>
                  <div className={`order-status ${getStatusClass(booking.status)}`}>
                    {booking.status.replace('_', '-')}
                  </div>
                </div>
                
                <div className="order-details-grid">
                  <div className="detail-item">
                    <span className="detail-label">Check-in</span>
                    <span className="detail-value">{formatDate(booking.checkInDate)}</span>
                  </div>
                  <div className="detail-item">
                    <span className="detail-label">Check-out</span>
                    <span className="detail-value">{formatDate(booking.checkOutDate)}</span>
                  </div>
                  <div className="detail-item">
                    <span className="detail-label">Price/Night</span>
                    <span className="detail-value">${booking.roomPriceSnapshot}</span>
                  </div>
                </div>

                <div className="order-footer">
                  <div className="order-total">${booking.totalPrice} <span>/ total</span></div>
                  
                  {/* 绑定点击事件，把当前订单的 id 传进去 */}
                  {booking.status === 'PENDING' && (
                    <button 
                      className="action-btn" 
                      onClick={() => handleCancelBooking(booking.id)}
                    >
                      Cancel Booking
                    </button>
                  )}
                  
                  {booking.status === 'COMPLETED' && (
                    <button className="action-btn">Book Again</button>
                  )}
                </div>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}