// src/pages/admin/AdminBookings.jsx
import { useState, useEffect } from 'react';
import axiosClient from '../api/axiosClient';
import './AdminBookings.css';

export default function AdminBookings() {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  
  // 控制详情弹窗
  const [selectedBooking, setSelectedBooking] = useState(null);

  const fetchBookings = async () => {
    try {
      const response = await axiosClient.get('/api/admin/all_bookings');
      setBookings(response.data || response);
    } catch (error) {
      alert(error.response?.data?.message || 'Failed to fetch bookings');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchBookings();
  }, []);

  // 状态流转
  const handleStatusChange = async (id, action) => {
    const confirmMsg = action === 'check_in' 
      ? 'Confirm guest check-in?' 
      : 'Confirm guest check-out (completed)?';
      
    if (!window.confirm(confirmMsg)) return;

    try {
      await axiosClient.put(`/api/admin/booking/${action}/${id}`);
      alert('Status updated successfully.');
      fetchBookings(); // 刷新列表
    } catch (error) {
      alert(error.response?.data?.message || 'Action failed.');
    }
  };

  if (loading) return <div className="admin-loading">Loading...</div>;

  return (
    <div className="admin-room-types">
      <div className="admin-page-header">
        <h1>All Bookings</h1>
      </div>

      <div className="admin-table-container">
        <table className="admin-table">
          <thead>
            <tr>
              <th>Order ID</th>
              <th>Guest</th>
              <th>Room Type</th>
              <th>Dates</th>
              <th>Total Price</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.bookingId}>
                <td>{booking.bookingId}</td>
                <td>{booking.userName}</td>
                <td>{booking.roomTypeSnapshot}</td>
                <td>{booking.checkInDate} to {booking.checkOutDate}</td>
                <td>${booking.totalPrice}</td>
                <td>
                  <span className={`admin-status-badge status-${booking.status}`}>
                    {booking.status.replace('_', '-')}
                  </span>
                </td>
                <td>
                  <div className="admin-btn-group">
                    <button 
                      className="admin-btn-sm" 
                      onClick={() => setSelectedBooking(booking)}
                    >
                      Details
                    </button>
                    {booking.status === 'PENDING' && (
                      <button 
                        className="admin-btn-sm success" 
                        onClick={() => handleStatusChange(booking.bookingId, 'check_in')}
                      >
                        Check-in
                      </button>
                    )}
                    {booking.status === 'CHECKED_IN' && (
                      <button 
                        className="admin-btn-sm success" 
                        onClick={() => handleStatusChange(booking.bookingId, 'completed')}
                      >
                        Complete
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
            {bookings.length === 0 && (
              <tr>
                <td colSpan="7" style={{ textAlign: 'center', padding: '40px' }}>No bookings found.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {/* ================= 订单详情弹窗 ================= */}
      {selectedBooking && (
        <div className="admin-modal-overlay" onClick={() => setSelectedBooking(null)}>
          <div className="admin-modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="admin-modal-header">
              <h2>Order {selectedBooking.bookingId}</h2>
              <button className="close-btn" onClick={() => setSelectedBooking(null)}>×</button>
            </div>
            
            <div className="admin-modal-body">
              {/* 用户信息 */}
              <div className="detail-section">
                <h3>Guest Information</h3>
                <div className="detail-grid">
                  {/* 分开显示昵称和真实姓名 */}
                  <div><span className="label">Username</span> {selectedBooking.userName}</div>
                  <div><span className="label">Last Name</span> {selectedBooking.userLastName}</div>
                  <div style={{ gridColumn: 'span 2' }}>
                    <span className="label">Email</span> {selectedBooking.userEmail}
                  </div>
                </div>
              </div>

              {/* 房间信息 */}
              <div className="detail-section">
                <h3>Room Details</h3>
                <div className="detail-grid">
                  <div><span className="label">Room Number</span> {selectedBooking.roomDto?.roomNum || 'N/A'}</div>
                  <div><span className="label">Room Type</span> {selectedBooking.roomDto?.roomTypeDto?.roomType}</div>
                </div>
              </div>

              {/* 预订信息（快照） */}
              <div className="detail-section highlight-section">
                <h3>Booking Details (Snapshot)</h3>
                <div className="detail-grid">
                  <div><span className="label">Check-in</span> {selectedBooking.checkInDate}</div>
                  <div><span className="label">Check-out</span> {selectedBooking.checkOutDate}</div>
                  <div><span className="label">Price/Night</span> ${selectedBooking.roomPriceSnapshot}</div>
                  <div><span className="label">Total Price</span> ${selectedBooking.totalPrice}</div>
                  <div><span className="label">Status</span> 
                    <span className={`admin-status-badge status-${selectedBooking.status}`}>
                      {selectedBooking.status.replace('_', '-')}
                    </span>
                  </div>
                </div>
              </div>
            </div>

            <div className="admin-modal-footer">
              <button className="admin-btn-save" onClick={() => setSelectedBooking(null)}>Close</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}