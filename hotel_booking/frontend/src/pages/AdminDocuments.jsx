// src/pages/admin/AdminDocuments.jsx
import { useState, useEffect, useRef } from 'react';
import axiosClient from '../api/axiosClient';
import './AdminDocuments.css';

export default function AdminDocuments() {
  // 👇 1. 初始状态一定是空数组 []，而不是 null
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const fileInputRef = useRef(null);

  // 格式化状态展示
  const formatStatus = (status) => {
    if (!status) return '-';
    // 把 INDEXED 变成 Indexed
    return status.charAt(0) + status.slice(1).toLowerCase();
  };

  const fetchDocuments = async () => {
    try {
      const response = await axiosClient.get('/api/admin/documents/list_all');
      
      // 👇 修复点：直接去取 response.data.data
      let docList = [];
      
      // 优先适配你的 ApiResponse 结构体
      if (response && response.data && Array.isArray(response.data.data)) {
        docList = response.data.data;
      } 
      // 兜底1：如果直接返回的是数组
      else if (response && Array.isArray(response.data)) {
        docList = response.data;
      }
      // 兜底2：如果 response 本身就是数组
      else if (Array.isArray(response)) {
        docList = response;
      }
      
      setDocuments(docList);
    } catch (error) {
      alert(error.response?.data?.message || 'Failed to fetch documents');
      setDocuments([]); // 发生错误时重置为空数组
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDocuments();
  }, []);

  const handleUploadClick = () => {
    fileInputRef.current?.click();
  };

  const handleFileChange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;

    if (file.size > 25 * 1024 * 1024) {
      return alert('File size exceeds 25MB limit.');
    }

    const formData = new FormData();
    formData.append('file', file);

    setUploading(true);
    try {
      await axiosClient.post('/api/admin/documents/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      alert('Document uploaded successfully!');
      fetchDocuments(); 
    } catch (error) {
      alert(error.response?.data?.message || 'Upload failed.');
    } finally {
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Are you sure you want to delete this document?')) return;
    try {
      await axiosClient.delete(`/api/admin/documents/${id}`);
      alert('Document deleted successfully.');
      fetchDocuments();
    } catch (error) {
      alert(error.response?.data?.message || 'Delete failed.');
    }
  };

  const formatSize = (bytes) => {
    if (!bytes) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
  };

  if (loading) return <div className="admin-loading">Loading...</div>;

  return (
    <div className="admin-room-types">
      <div className="admin-page-header">
        <h1>Knowledge Documents</h1>
      </div>

      <div className="upload-container" onClick={handleUploadClick}>
        <input 
          type="file" 
          ref={fileInputRef} 
          onChange={handleFileChange} 
          style={{ display: 'none' }} 
          accept=".pdf,.doc,.docx,.txt"
        />
        <div className="upload-icon">↑</div>
        <div className="upload-text">
          {uploading ? 'Uploading and parsing...' : 'Click to upload or drag a document (PDF, DOCX, TXT)'}
        </div>
      </div>

      <div className="admin-table-container">
        <table className="admin-table">
          <thead>
            <tr>
              <th>File Name</th>
              <th>Size</th>
              <th>Chunks</th>
              <th>Status</th>
              <th>Uploaded At</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {/* 👇 3. 渲染前再次判空，双保险 */}
            {documents && documents.length > 0 ? (
              documents.map((doc) => (
                <tr key={doc.id}>
                  <td><span style={{ fontWeight: 500 }}>{doc.filename}</span></td>
                  <td>{formatSize(doc.fileSize)}</td>
                  <td>{doc.totalChunks || '-'}</td>
                  <td>
                    <span className={`admin-status-badge status-${doc.status}`}>
                      {formatStatus(doc.status)}
                    </span>
                  </td>
                  <td>{doc.createdAt ? new Date(doc.createdAt).toLocaleString() : '-'}</td>
                  <td>
                    <div className="admin-btn-group">
                      <button 
                        className="admin-btn-sm danger" 
                        onClick={() => handleDelete(doc.id)}
                      >
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan="6" style={{ textAlign: 'center', padding: '40px', color: '#999', fontStyle: 'italic' }}>
                  No documents found. Upload a file to get started.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}