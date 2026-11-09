// src/pages/admin/AdminRoomTypes.jsx
import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './AdminRoomTypes.css';

export default function AdminRoomTypes() {
  const [rooms, setRooms] = useState([]);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  const fetchRoomTypes = async () => {
    try {
      const response = await axiosClient.get('/api/admin/all_room_types');
      setRooms(response.data || response); // 根据你的拦截器返回调整
    } catch (error) {
      alert(error.response?.data?.message || '获取房型失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchRoomTypes();
  }, []);

  const handleToggleStatus = async (id, isCurrentlyAvailable) => {
    const action = isCurrentlyAvailable ? 'disable' : 'enable';
    const confirmMsg = isCurrentlyAvailable ? '确定要下架该房型吗？' : '确定要上架该房型吗？';
    
    if (!window.confirm(confirmMsg)) return;

    try {
      await axiosClient.put(`/api/admin/room_type/${action}/${id}`);
      alert('操作成功');
      fetchRoomTypes(); // 刷新列表
    } catch (error) {
      alert(error.response?.data?.message || '操作失败');
    }
  };

  if (loading) return <div className="admin-loading">Loading...</div>;

  return (
    <div className="admin-room-types">
      <div className="admin-page-header">
        <h1>Room Types Management</h1>
        {/* 如果后端有新增房型接口，这里可以指向新增页 */}
        <button 
        className="admin-add-btn"
        onClick={() => navigate('/admin/room-types/add')}
        >+ Add New Type</button>
      </div>

      <div className="admin-list-container">
        {rooms.map((room) => (
          <div className="admin-result-card" key={room.id}>
            <div className="admin-result-image">
              {room.photo ? (
                <img src={`data:image/jpeg;base64,${room.photo}`} alt={room.roomType} />
              ) : (
                <div className="admin-no-image">No Image</div>
              )}
            </div>
            
            <div className="admin-result-info">
              <div className="admin-info-header">
                <h3 className="admin-result-title">{room.roomType}</h3>
                <span className={`admin-status-badge ${room.isAvailable ? 'enabled' : 'disabled'}`}>
                  {room.isAvailable ? 'Enabled' : 'Disabled'}
                </span>
              </div>
              
              <div className="admin-result-features">
                <span>${room.price} / night</span>
                <span>Max {room.totalGuests} Guests</span>
              </div>
              
              <p className="admin-result-desc">{room.description}</p>
              
              <div className="admin-result-action">
                <div className="admin-btn-group">
                  <button 
                    className="admin-btn-sm" 
                    onClick={() => navigate(`/admin/room-types/edit/${room.id}`, { state: { room } })}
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
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}