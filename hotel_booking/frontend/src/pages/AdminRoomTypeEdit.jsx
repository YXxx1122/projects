// src/pages/admin/AdminRoomTypeEdit.jsx
import { useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import './AdminRoomTypeEdit.css';

export default function AdminRoomTypeEdit() {
  const { id } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  
  // 从路由状态获取原来的房型数据
  const originalRoom = location.state?.room;

  // 表单状态
  const [formData, setFormData] = useState({
    price: originalRoom?.price || '',
    description: originalRoom?.description || '',
    totalGuests: originalRoom?.totalGuests || 1,
  });
  
  // 图片状态（由于含有文件上传，特殊处理）
  const [photoFile, setPhotoFile] = useState(null);
  const [photoPreview, setPhotoPreview] = useState(
    originalRoom?.photo ? `data:image/jpeg;base64,${originalRoom.photo}` : null
  );

  const [loading, setLoading] = useState(false);

  const handleTextChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleFileChange = (e) => {
    const file = e.target.files[0];
    if (file) {
      setPhotoFile(file);
      // 生成本地预览
      const reader = new FileReader();
      reader.onloadend = () => setPhotoPreview(reader.result);
      reader.readAsDataURL(file);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);

    // 因为 DTO 中有 MultipartFile，所以必须用 FormData 提交
    const data = new FormData();
    data.append('price', formData.price);
    data.append('description', formData.description);
    data.append('totalGuests', formData.totalGuests);
    if (photoFile) {
      data.append('photo', photoFile);
    }

    try {
      await axiosClient.post(`/api/admin/room_type/update/${id}`, data);
      alert('Room Type updated successfully.');
      navigate('/admin/room-types');
    } catch (error) {
      alert(error.response?.data?.message || 'Update failed.');
    } finally {
      setLoading(false);
    }
  };

  if (!originalRoom) {
    return <div style={{ textAlign: 'center', marginTop: '100px' }}>Room data lost. <button onClick={() => navigate('/admin/room-types')}>Go Back</button></div>;
  }

  return (
    <div className="admin-edit-container">
      <div className="admin-edit-header">
        <h1>Edit Room Type</h1>
        <p>{originalRoom.roomType}</p>
      </div>

      <div className="admin-edit-card">
        <form onSubmit={handleSubmit} className="admin-edit-form">
          
          {/* 图片上传与预览区域 */}
          <div className="admin-upload-section">
            <label className="admin-upload-label">Room Photo</label>
            <div className="admin-upload-box">
              {photoPreview ? (
                <img src={photoPreview} alt="Preview" className="admin-preview-img" />
              ) : (
                <div className="admin-no-image">No Photo</div>
              )}
              <input type="file" accept="image/*" onChange={handleFileChange} className="admin-file-input" id="photo-upload" />
              <label htmlFor="photo-upload" className="admin-upload-btn">Choose New Photo</label>
            </div>
          </div>

          <div className="admin-edit-fields">
            <div className="admin-input-group">
              <label>Price per Night ($)</label>
              <input type="number" name="price" value={formData.price} onChange={handleTextChange} required />
            </div>
            
            <div className="admin-input-group">
              <label>Max Guests Capacity</label>
              <input type="number" name="totalGuests" value={formData.totalGuests} onChange={handleTextChange} required />
            </div>

            <div className="admin-input-group full-width">
              <label>Description</label>
              <textarea name="description" value={formData.description} onChange={handleTextChange} rows="5" />
            </div>
          </div>

          <div className="admin-edit-actions">
            <button type="button" className="admin-btn-cancel" onClick={() => navigate(-1)}>Cancel</button>
            <button type="submit" className="admin-btn-save" disabled={loading}>
              {loading ? 'Saving...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}