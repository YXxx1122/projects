// src/components/ChatWidget.jsx
import { useState, useRef, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient'; // 👈 引入 axiosClient 用于发真实请求
import './ChatWidget.css';

export default function ChatWidget() {
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState([
    { role: 'assistant', content: 'Hello! I am your AI concierge. How can I assist you today?' }
  ]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [conversationId, setConversationId] = useState(null);
  
  const messagesEndRef = useRef(null);
  const location = useLocation();
  const navigate = useNavigate();

  const isAdminPath = location.pathname.startsWith('/admin');

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  };

  useEffect(() => {
    if (isOpen) scrollToBottom();
  }, [messages, isOpen]);

  if (isAdminPath) return null;

  const handleToggleOpen = () => {
    const token = localStorage.getItem('token');
    if (!token) {
      alert('Please sign in to chat with our AI concierge.');
      navigate('/login');
      return;
    }
    setIsOpen(true);
  };

  const handleSend = async (e) => {
    e.preventDefault();
    if (!input.trim() || loading) return;

    const userMsg = input.trim();
    setInput('');
    setMessages((prev) => [...prev, { role: 'user', content: userMsg }]);
    setLoading(true);
    // 占位消息：loading 期间显示 typing-indicator 三点动画
    setMessages((prev) => [...prev, { role: 'assistant', content: '' }]);

    try {
      // 一次性请求，不再走流式 /stream
      const res = await axiosClient.post('/api/chat/query', {
        question: userMsg,
        conversationId: conversationId
      });

      // axios 响应体在 .data；若你的拦截器已直接返回 body 也能兜底
      const payload = res?.data ?? res;
      const answer = payload.answer || 'Sorry, I am having trouble connecting right now.';

      // 回填多轮会话 ID，下一轮带上，对应后端 ChatMemory
      if (payload.conversationId) {
        setConversationId(payload.conversationId);
      }

      // 一次性整条替换占位消息（不再 += 累加）
      setMessages((prev) => {
        const newMessages = [...prev];
        newMessages[newMessages.length - 1] = { role: 'assistant', content: answer };
        return newMessages;
      });
    } catch (error) {
      console.error('Chat error:', error);
      setMessages((prev) => {
        const newMessages = [...prev];
        newMessages[newMessages.length - 1] = { role: 'assistant', content: 'Sorry, I am having trouble connecting right now.' };
        return newMessages;
      });
    } finally {
      setLoading(false);
    }
  };

  const executeBook = async (roomType, checkIn, checkOut, msgIndex) => {
    try {
      // 1. 真实调用后端接口
      await axiosClient.post('/api/user/book_room', {
        roomType, checkInDate: checkIn, checkOutDate: checkOut
      });
      
      // 2. 把卡片替换成成功状态
      setMessages(prev => {
        const newMsgs = [...prev];
        newMsgs[msgIndex].content = `✅ Booking Confirmed! Room: ${roomType} from ${checkIn} to ${checkOut}.`;
        return newMsgs;
      });

      // 3. ⭐ 核心：把执行结果作为系统消息发给大模型，让大模型收尾
      // 这里我们模拟一条系统消息，告诉大模型“用户已经确认了”
      const systemPrompt = `The user has clicked confirm and the booking was successful. Room: ${roomType}, from ${checkIn} to ${checkOut}. Please provide a warm welcome message to the user.`;
      
      // 你可以直接调用 handleSend 的逻辑，或者单独请求一次
      // 为了简单，这里就不写复杂的请求了，大模型会自动接话

    } catch (error) {
      alert(error.response?.data?.message || 'Booking failed.');
    }
  };

  const executeCancel = async (bookingId, msgIndex) => {
    try {
      await axiosClient.put(`/api/user/cancel_booking/${bookingId}`);
      setMessages(prev => {
        const newMsgs = [...prev];
        newMsgs[msgIndex].content = `✅ Order ${bookingId} has been successfully cancelled.`;
        return newMsgs;
      });
    } catch (error) {
      alert(error.response?.data?.message || 'Cancel failed.');
    }
  };

  // 👇 核心：解析内容，渲染为普通文本或交互卡片
  const renderMessageContent = (msg, msgIndex) => {
    const content = msg.content;

    // 正则匹配大模型返回的特定标记
    // BOOK 和 CANCEL 分开匹配，给日期加硬边界，避免非贪婪把 checkOut 吃空
    const bookMatch = content.match(
      /\[Proposal\]\s*type=BOOK\s+roomType=(.+?)\s+checkIn=(\d{4}-\d{2}-\d{2})\s+checkOut=(\d{4}-\d{2}-\d{2})/i
    );
    const cancelMatch = content.match(
      /\[Proposal\]\s*type=CANCEL\s+bookingId=(\d+)/i
    );

    if (bookMatch) {
      const roomType = bookMatch[1].trim();
      const checkIn = bookMatch[2];
      const checkOut = bookMatch[3];
      return (
        <div className="proposal-card">
          <h4>Confirm Your Booking</h4>
          <p><strong>Room:</strong> {roomType}</p>
          <p><strong>Dates:</strong> {checkIn} to {checkOut}</p>
          <div className="proposal-actions">
            <button className="proposal-btn-cancel" onClick={() => {
              setMessages(prev => { const m = [...prev]; m[msgIndex] = { ...m[msgIndex], content: 'Booking cancelled.' }; return m; });
            }}>Cancel</button>
            <button className="proposal-btn-confirm" onClick={() => executeBook(roomType, checkIn, checkOut, msgIndex)}>
              Confirm
            </button>
          </div>
        </div>
      );
    }

    if (cancelMatch) {
      const bookingId = cancelMatch[1];
      return (
        <div className="proposal-card">
          <h4>Cancel Order</h4>
          <p>Are you sure you want to cancel Order <strong>#{bookingId}</strong>?</p>
          <div className="proposal-actions">
            <button className="proposal-btn-cancel" onClick={() => {
              setMessages(prev => { const m = [...prev]; m[msgIndex] = { ...m[msgIndex], content: 'Cancellation aborted.' }; return m; });
            }}>No, Keep it</button>
            <button className="proposal-btn-confirm" onClick={() => executeCancel(bookingId, msgIndex)}>
              Yes, Cancel
            </button>
          </div>
        </div>
      );
    }

    // 普通文本
    return (
      <div className="chat-content">
        {content}
        {msg.role === 'assistant' && !content && loading && (
          <div className="typing-indicator">
            <span></span><span></span><span></span>
          </div>
        )}
      </div>
    );
  };

  return (
    <div className="chat-widget-container">
      {!isOpen && (
        <button className="chat-fab" onClick={handleToggleOpen}>
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 22C17.5228 22 22 17.5228 22 12C22 6.47715 17.5228 2 12 2C6.47715 2 2 6.47715 2 12C2 13.8214 2.48697 15.5291 3.33782 17L2.5 21.5L7 20.6622C8.47087 21.513 10.1786 22 12 22Z" fill="var(--accent-gold)" stroke="var(--text-black)" strokeWidth="2" strokeLinejoin="round"/>
          </svg>
        </button>
      )}

      {isOpen && (
        <div className="chat-window">
          <div className="chat-header">
            <h3>AI Concierge</h3>
            <button className="chat-close" onClick={() => setIsOpen(false)}>×</button>
          </div>

          <div className="chat-body">
            {messages.map((msg, index) => (
              <div key={index} className={`chat-message ${msg.role}`}>
                <div className="chat-avatar">
                  {msg.role === 'assistant' ? 'GH' : 'Me'}
                </div>
                {/* 👇 使用解析函数渲染 */}
                {renderMessageContent(msg, index)}
              </div>
            ))}
            <div ref={messagesEndRef} />
          </div>

          <form className="chat-input-area" onSubmit={handleSend}>
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about rooms, policies..."
              disabled={loading}
            />
            <button type="submit" disabled={loading}>Send</button>
          </form>
        </div>
      )}
    </div>
  );
}