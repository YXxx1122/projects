// src/pages/admin/AdminRoomTypeAdd.jsx
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './AdminRoomTypeEdit.css';

export default function AdminRoomTypeAdd() {
  const navigate = useNavigate();
  
  // 表单状态（全空）
  const [formData, setFormData] = useState({
    roomType: '', // 新增页需要填房型名称
    price: '',
    description: '',
    totalGuests: 1,
  });
  
  const [photoFile, setPhotoFile] = useState(null);
  const [photoPreview, setPhotoPreview] = useState(null);
  const [loading, setLoading] = useState(false);

  const handleTextChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleFileChange = (e) => {
    const file = e.target.files[0];
    if (file) {
      setPhotoFile(file);
      const reader = new FileReader();
      reader.onloadend = () => setPhotoPreview(reader.result);
      reader.readAsDataURL(file);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);

    const data = new FormData();
    data.append('roomType', formData.roomType);
    data.append('price', formData.price);
    data.append('description', formData.description);
    data.append('totalGuests', formData.totalGuests);
    if (photoFile) {
      data.append('photo', photoFile);
    }

    try {
      // 调用新增接口
      await axiosClient.post(`/api/admin/room_type/add`, data);
      alert('Room Type added successfully.');
      // 跳回列表页并触发刷新
      navigate('/admin/room-types', { state: { refresh: Date.now() } });
    } catch (error) {
      console.error(error);
      alert(error.response?.data?.message || 'Add failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="admin-edit-container">
      <div className="admin-edit-header">
        <h1>Add New Room Type</h1>
        <p>Create a new category of rooms for booking.</p>
      </div>

      <div className="admin-edit-card">
        <form onSubmit={handleSubmit} className="admin-edit-form">
          
          {/* 图片上传 */}
          <div className="admin-upload-section">
            <label className="admin-upload-label">Room Photo</label>
            <div className="admin-upload-box">
              {photoPreview ? (
                <img src={photoPreview} alt="Preview" className="admin-preview-img" />
              ) : (
                <div className="admin-no-image">Click below to upload</div>
              )}
              <input type="file" accept="image/*" onChange={handleFileChange} className="admin-file-input" id="photo-upload" />
              <label htmlFor="photo-upload" className="admin-upload-btn">Choose Photo</label>
            </div>
          </div>

          <div className="admin-edit-fields">
            {/* 新增页多了一个房型名称输入框 */}
            <div className="admin-input-group full-width">
              <label>Room Type Name</label>
              <input type="text" name="roomType" value={formData.roomType} onChange={handleTextChange} placeholder="e.g. Lingnan Garden Suite" required />
            </div>

            <div className="admin-input-group">
              <label>Price per Night ($)</label>
              <input type="number" name="price" value={formData.price} onChange={handleTextChange} placeholder="e.g. 300" required />
            </div>
            
            <div className="admin-input-group">
              <label>Max Guests Capacity</label>
              <input type="number" name="totalGuests" value={formData.totalGuests} onChange={handleTextChange} placeholder="e.g. 2" required />
            </div>

            <div className="admin-input-group full-width">
              <label>Description</label>
              <textarea name="description" value={formData.description} onChange={handleTextChange} rows="5" placeholder="Describe the room..." />
            </div>
          </div>

          <div className="admin-edit-actions">
            <button type="button" className="admin-btn-cancel" onClick={() => navigate(-1)}>Cancel</button>
            <button type="submit" className="admin-btn-save" disabled={loading}>
              {loading ? 'Saving...' : 'Save Room Type'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}