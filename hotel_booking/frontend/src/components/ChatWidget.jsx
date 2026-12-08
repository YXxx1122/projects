// src/components/ChatWidget.jsx
import { useState, useRef, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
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

  // 判断是否是管理员页面（管理员页面不需要这个悬浮球）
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

    // 先插入一条空的 assistant 消息，用于接收流式输出
    setMessages((prev) => [...prev, { role: 'assistant', content: '' }]);

    try {
      const token = localStorage.getItem('token');
      
      // 使用原生的 fetch 处理 SSE 流式输出
      const response = await fetch('/api/chat/stream', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify({
          question: userMsg,
          conversationId: conversationId
        })
      });

      if (!response.ok) {
        throw new Error('Network response was not ok');
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder('utf-8');
      let fullContent = '';

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;

        // 解码当前收到的数据块
        const chunk = decoder.decode(value, { stream: true });
        
        // 按照 SSE 格式，每一行是以 data: 开头的，我们把它切分并清洗
        const lines = chunk.split('\n');
        for (const line of lines) {
          if (line.trim().startsWith('data:')) {
            // 提取 data: 后面的真实文本，并去掉 [DONE] 标记
            let text = line.substring(5).trim();
            if (text === '[DONE]') continue;
            
            fullContent += text;

            // 实时更新最后一条消息的内容
            setMessages((prev) => {
              const newMessages = [...prev];
              newMessages[newMessages.length - 1] = { role: 'assistant', content: fullContent };
              return newMessages;
            });
          }
        }
      }

      // 如果后端在响应头里返回了 conversationId，可以在这里捕获（可选）
      // 目前先假设后端没有传，前端每次新建对话时传 null 即可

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

  return (
    <div className="chat-widget-container">
      {/* 悬浮的金色小球 */}
      {!isOpen && (
        <button className="chat-fab" onClick={handleToggleOpen}>
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
            <path d="M12 22C17.5228 22 22 17.5228 22 12C22 6.47715 17.5228 2 12 2C6.47715 2 2 6.47715 2 12C2 13.8214 2.48697 15.5291 3.33782 17L2.5 21.5L7 20.6622C8.47087 21.513 10.1786 22 12 22Z" fill="var(--accent-gold)" stroke="var(--text-black)" strokeWidth="2" strokeLinejoin="round"/>
          </svg>
        </button>
      )}

      {/* 聊天面板 */}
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
                <div className="chat-content">
                  {msg.content}
                  {/* 如果内容为空且正在加载，显示打字圈圈 */}
                  {msg.role === 'assistant' && !msg.content && loading && (
                    <div className="typing-indicator">
                      <span></span><span></span><span></span>
                    </div>
                  )}
                </div>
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