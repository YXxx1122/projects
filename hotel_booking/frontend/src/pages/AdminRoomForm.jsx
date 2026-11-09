// src/pages/admin/AdminRoomForm.jsx
import { useState, useEffect } from 'react';
import { useNavigate, useParams, useLocation } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './AdminRoomTypeEdit.css'; // 直接复用之前的表单样式

export default function AdminRoomForm() {
  const { id } = useParams(); // 如果有 id 就是编辑，没有就是新增
  const location = useLocation();
  const navigate = useNavigate();
  
  const isEditMode = Boolean(id);
  // 编辑模式获取之前传过来的房间数据
  const originalRoom = location.state?.room;

  const [formData, setFormData] = useState({
    roomNum: originalRoom?.roomNum || '',
    roomType: originalRoom?.roomTypeDto?.roomType || '',
  });

  const [roomTypes, setRoomTypes] = useState([]);
  const [loading, setLoading] = useState(false);

  // 页面加载时，获取所有房型供下拉框选择
  useEffect(() => {
    const fetchTypes = async () => {
      try {
        const response = await axiosClient.get('/api/admin/all_room_types');
        // 只保留上架的房型
        const availableTypes = (response.data || response).filter(t => t.isAvailable);
        setRoomTypes(availableTypes);
      } catch (error) {
        console.error("Failed to fetch room types", error);
      }
    };
    fetchTypes();
  }, []);

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!formData.roomType) {
      return alert('Please select a room type.');
    }
    
    setLoading(true);

    // 构造后端 DTO (AdminRoomAddRequest / AdminRoomUpdateRequest)
    const payload = {
      roomNum: formData.roomNum,
      roomType: formData.roomType
    };

    try {
      if (isEditMode) {
        await axiosClient.post(`/api/admin/room/update/${id}`, payload);
        alert('Room updated successfully.');
      } else {
        await axiosClient.post('/api/admin/room/add', payload);
        alert('Room added successfully.');
      }
      navigate('/admin/rooms', { state: { refresh: Date.now() } });
    } catch (error) {
      alert(error.response?.data?.message || 'Operation failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="admin-edit-container" style={{ maxWidth: '500px' }}> 
      {/* 容器变窄一点，因为内容少，看起来更精致 */}
      <div className="admin-edit-header">
        <h1>{isEditMode ? 'Edit Physical Room' : 'Add Physical Room'}</h1>
        <p>{isEditMode ? 'Modify room details' : 'Add a specific room number to an existing type.'}</p>
      </div>

      <div className="admin-edit-card">
        <form onSubmit={handleSubmit} className="admin-edit-form">
          
          <div className="admin-edit-fields" style={{ gridTemplateColumns: '1fr' }}>
            
            {/* 房间号 */}
            <div className="admin-input-group">
              <label>Room Number</label>
              <input 
                type="text" 
                name="roomNum" 
                value={formData.roomNum} 
                onChange={handleChange} 
                placeholder="e.g. 1101" 
                required 
              />
            </div>

            {/* 房型选择 */}
            <div className="admin-input-group">
              <label>Belong to Room Type</label>
              <select 
                name="roomType" 
                value={formData.roomType} 
                onChange={handleChange}
                required
                style={{
                  border: 'none',
                  borderBottom: '1px solid var(--border-light)',
                  padding: '10px 0',
                  fontSize: '15px',
                  fontFamily: 'inherit',
                  color: 'var(--text-black)',
                  background: 'transparent',
                  outline: 'none',
                  cursor: 'pointer'
                }}
              >
                <option value="" disabled>Select a room type...</option>
                {roomTypes.map(type => (
                  <option key={type.id} value={type.roomType}>
                    {type.roomType}
                  </option>
                ))}
              </select>
            </div>

          </div>

          <div className="admin-edit-actions">
            <button type="button" className="admin-btn-cancel" onClick={() => navigate(-1)}>Cancel</button>
            <button type="submit" className="admin-btn-save" disabled={loading}>
              {loading ? 'Saving...' : 'Save Room'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}