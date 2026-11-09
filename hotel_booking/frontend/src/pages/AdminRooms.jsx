// src/pages/admin/AdminRooms.jsx
import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './AdminRooms.css';

export default function AdminRooms() {
  const [rooms, setRooms] = useState([]);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  const fetchRooms = async () => {
    try {
      const response = await axiosClient.get('/api/admin/all_rooms');
      setRooms(response.data || response);
    } catch (error) {
      alert(error.response?.data?.message || '获取房间失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchRooms();
  }, []);

  const handleToggleStatus = async (id, isCurrentlyAvailable) => {
    const action = isCurrentlyAvailable ? 'disable' : 'enable';
    const confirmMsg = isCurrentlyAvailable ? '确定要下架该房间吗？' : '确定要上架该房间吗？';
    
    if (!window.confirm(confirmMsg)) return;

    try {
      await axiosClient.put(`/api/admin/room/${action}/${id}`);
      alert('操作成功');
      fetchRooms();
    } catch (error) {
      alert(error.response?.data?.message || '操作失败');
    }
  };

  if (loading) return <div className="admin-loading">Loading...</div>;

  return (
    <div className="admin-room-types">
      <div className="admin-page-header">
        <h1>Physical Rooms</h1>
        <button 
          className="admin-add-btn"
          onClick={() => navigate('/admin/rooms/add')}
        >
          + Add New Room
        </button>
      </div>

      <div className="admin-table-container">
        <table className="admin-table">
          <thead>
            <tr>
              <th>Room No.</th>
              <th>Room Type</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {rooms.map((room) => (
              <tr key={room.id}>
                <td><span className="room-number">{room.roomNum}</span></td>
                <td>{room.roomTypeDto?.roomType || 'N/A'}</td>
                <td>
                  <span className={`admin-status-badge ${room.isAvailable ? 'enabled' : 'disabled'}`}>
                    {room.isAvailable ? 'Enabled' : 'Disabled'}
                  </span>
                </td>
                <td>
                  <div className="admin-btn-group">
                    <button 
                      className="admin-btn-sm" 
                      onClick={() => navigate(`/admin/rooms/edit/${room.id}`, { state: { room, rooms } })}
                    >
                      Edit
                    </button>
                    <button 
                      className={`admin-btn-sm ${room.isAvailable ? 'danger' : 'success'}`}
                      onClick={() => handleToggleStatus(room.id, room.isAvailable)}
                    >
                      {room.isAvailable ? 'Disable' : 'Enable'}
                    </button>
                  </div>
                </td>
              </tr>
            ))}
            {rooms.length === 0 && (
              <tr>
                <td colSpan="4" style={{ textAlign: 'center', padding: '40px' }}>No rooms found.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}