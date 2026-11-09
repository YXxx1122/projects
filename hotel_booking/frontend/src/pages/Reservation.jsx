// src/pages/Reservation.jsx
import { useState, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './Reservation.css';

export default function Reservation() {
  const location = useLocation();
  const navigate = useNavigate();
  const room = location.state?.room;

  // 如果没有房型数据，直接踢回房间列表
  useEffect(() => {
    if (!room) {
      navigate('/rooms');
    }
  }, [room, navigate]);

  const [checkIn, setCheckIn] = useState('');
  const [checkOut, setCheckOut] = useState('');
  const [loading, setLoading] = useState(false);

  // 计算天数和总价
  const calculateDays = () => {
    if (!checkIn || !checkOut) return 0;
    const start = new Date(checkIn);
    const end = new Date(checkOut);
    const diffTime = end - start;
    if (diffTime <= 0) return 0;
    return Math.ceil(diffTime / (1000 * 60 * 60 * 24));
  };

  const days = calculateDays();
  const totalPrice = days * (room?.price || 0);

  // 获取今天的日期，用于限制用户不能选过去的日子
  const today = new Date().toISOString().split('T')[0];

  const handleConfirm = async () => {
    if (!checkIn || !checkOut) {
      return alert('Please select both check-in and check-out dates.');
    }
    if (days <= 0) {
      return alert('Check-out date must be after check-in date.');
    }

    setLoading(true);
    try {
      // 构造后端需要的 DTO
      const payload = {
        roomType: room.roomType,
        checkInDate: checkIn,
        checkOutDate: checkOut
      };

      await axiosClient.post('/api/user/book_room', payload);
      alert('Booking successful!');
      navigate('/my-bookings'); // 成功后跳转到我的订单页
    } catch (error) {
      alert(error.response?.data?.message || 'Booking failed, please try again.');
    } finally {
      setLoading(false);
    }
  };

  if (!room) return null;

  return (
    <div className="reservation-page">
      <div className="reservation-card">
        {/* 左侧：房型详情 */}
        <div className="room-preview">
          <div className="preview-image">
            {room.photo ? (
              <img src={`data:image/jpeg;base64,${room.photo}`} alt={room.roomType} />
            ) : (
              <div className="no-image">No Image</div>
            )}
          </div>
          <div className="preview-info">
            <h2>{room.roomType}</h2>
            <div className="preview-features">
              <span>${room.price} / Night</span>
              <span>Max {room.totalGuests} Guests</span>
            </div>
            <p className="preview-desc">{room.description}</p>
          </div>
        </div>

        {/* 右侧：预订表单 */}
        <div className="booking-form">
          <h3>Complete Your Booking</h3>
          
          <div className="input-group">
            <label>Check-in Date</label>
            <input 
              type="date" 
              min={today} 
              value={checkIn} 
              onChange={(e) => {
                setCheckIn(e.target.value);
                // 如果退房日期早于入住日期，清空退房日期
                if (checkOut && e.target.value >= checkOut) {
                  setCheckOut('');
                }
              }} 
            />
          </div>

          <div className="input-group">
            <label>Check-out Date</label>
            <input 
              type="date" 
              min={checkIn || today} // 退房日期不能早于入住日期
              value={checkOut} 
              onChange={(e) => setCheckOut(e.target.value)} 
            />
          </div>

          {/* 价格明细 */}
          <div className="price-summary">
            <div className="price-row">
              <span>${room.price} x {days} nights</span>
              <span>${totalPrice}</span>
            </div>
            <div className="price-row total">
              <span>Total</span>
              <span>${totalPrice}</span>
            </div>
          </div>

          <div className="action-buttons">
            <button className="btn-cancel" onClick={() => navigate(-1)}>
              Cancel
            </button>
            <button className="btn-confirm" onClick={handleConfirm} disabled={loading}>
              {loading ? 'Processing...' : 'Confirm Booking'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}