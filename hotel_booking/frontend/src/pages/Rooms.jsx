import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import './Rooms.css';

export default function Rooms() {
  const [rooms, setRooms] = useState([]);
  const [filter, setFilter] = useState('all');
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    const fetchRooms = async () => {
      try {
        const response = await axios.get('/api/public/room_types'); 
        setRooms(response.data);
      } catch (error) {
        alert(error.response?.data?.message);
      } finally {
        setLoading(false);
      }
    };
    fetchRooms();
  }, []);

  const filteredRooms = rooms.filter(room => {
    if (filter === 'all') return true;
    return room.totalGuests === parseInt(filter);
  });

  // 处理预订按钮点击
  const handleBookNow = (room) => {
    const token = localStorage.getItem('token');
    if (!token) {
      alert('Please sign in to book a room.');
      navigate('/login');
    } else {
      // 把整个 room 对象通过 state 传过去
      navigate('/reservation', { state: { room } });
    }
  };

  if (loading) return <div style={{ textAlign: 'center', marginTop: '100px' }}>Loading...</div>;

  return (
    <div>
      <div className="page-header">
        <h1>Rooms & Suites</h1>
        <p>A sanctuary of modern comfort and timeless elegance. Each room is thoughtfully designed to offer a serene retreat in the heart of the city.</p>
      </div>

      <div className="filter-section">
        <span className="filter-label">Filter by Guests:</span>
        {['all', '1', '2', '3'].map(type => (
          <button 
            key={type}
            className={`filter-btn ${filter === type ? 'active' : ''}`}
            onClick={() => setFilter(type)}
          >
            {type === 'all' ? 'All' : `${type} Guest${type === '1' ? '' : 's'}`}
          </button>
        ))}
      </div>

      <div className="rooms-container">
        {filteredRooms.length === 0 ? (
          <p style={{ textAlign: 'center', width: '100%', gridColumn: '1 / -1', color: '#666' }}>No rooms found for this filter.</p>
        ) : (
          filteredRooms.map((room, index) => (
            <div className="room-card" key={index}>
              <div className="room-image-container">
                {room.photo ? (
                  <img src={`data:image/jpeg;base64,${room.photo}`} alt={room.roomType} />
                ) : (
                  <div style={{ width: '100%', height: '100%', backgroundColor: '#f0f0f0', display: 'flex', alignItems: 'center', justifyContent: 'center', color: '#999' }}>
                    No Image Available
                  </div>
                )}
              </div>
              <div className="room-info">
                <h3 className="room-title">{room.roomType}</h3>
                <div className="room-desc">
                  {room.description}
                </div>
                
                <div className="room-features">
                  <div className="features-text">
                    <span>${room.price} / Night</span>
                    <span>Max {room.totalGuests} Guests</span>
                  </div>
                  <button 
                    className="book-btn"
                    onClick={() => handleBookNow(room)}
                  >
                    Book Now
                  </button>
                </div>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}