// src/App.jsx
import { BrowserRouter, Routes, Route } from 'react-router-dom';

// 引入布局
import Layout from './components/Layout';
import AdminLayout from './components/AdminLayout';

// 引入页面
import Home from './pages/Home'
import Rooms from './pages/Rooms'
import MyBookings from './pages/MyBookings';
import Register from './pages/Register';
import Login from './pages/Login';
import Reservation from './pages/Reservation';

import AdminHome from './pages/AdminHome';
import AdminLogin from './pages/AdminLogin';
import AdminRoomTypes from './pages/AdminRoomTypes';
import AdminRoomTypeEdit from './pages/AdminRoomTypeEdit';
import AdminRoomTypeAdd from './pages/AdminRoomTypeAdd';
import AdminRooms from './pages/AdminRooms';
import AdminRoomForm from './pages/AdminRoomForm';
import AdminBookings from './pages/AdminBookings';
import AdminDocuments from './pages/AdminDocuments';

import './App.css';

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* ================= 用户端路由 ================= */}
        {/* 父路由是 UserLayout，挂载时会自动渲染 Navbar */}
        <Route element={<Layout />}>
          <Route path="/" element={<Home />} />
          <Route path="/rooms" element={<Rooms />} />
          <Route path="/my-bookings" element={<MyBookings />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/reservation" element={<Reservation />} />
        </Route>

        {/* ================= 管理员端路由 ================= */}
        {/* 父路由是 AdminLayout，挂载时会自动渲染 AdminNavbar */}
        <Route element={<AdminLayout />}>
          <Route path="/admin" element={<AdminHome />} />
          <Route path="/admin/login" element={<AdminLogin />} />
          <Route path="/admin/room-types" element={<AdminRoomTypes />} />
          <Route path="/admin/room-types/edit/:id" element={<AdminRoomTypeEdit />} />
          <Route path="/admin/room-types/add" element={<AdminRoomTypeAdd />} />
          <Route path="/admin/rooms" element={<AdminRooms />} />
          <Route path="/admin/rooms/add" element={<AdminRoomForm />} />
          <Route path="/admin/rooms/edit/:id" element={<AdminRoomForm />} />
          <Route path="/admin/bookings" element={<AdminBookings />} />
          <Route path="/admin/documents" element={<AdminDocuments />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}