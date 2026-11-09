import { Outlet } from 'react-router-dom';
import Navbar from './Navbar';

export default function Layout() {
  return (
    <>
      <Navbar />
      {/* 这里的 Outlet 相当于一个占位符，子路由的页面会渲染在这里 */}
      <Outlet /> 
    </>
  );
}