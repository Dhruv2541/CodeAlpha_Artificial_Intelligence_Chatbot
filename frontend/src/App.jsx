import React, { useState, useEffect, useRef } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { 
  MessageSquare, 
  Database, 
  Sliders, 
  Bot, 
  User, 
  Trash2, 
  Plus, 
  Send, 
  Mic, 
  Sparkles, 
  RefreshCw, 
  Key, 
  Shield, 
  Activity, 
  HelpCircle, 
  BookOpen, 
  ChevronRight, 
  X, 
  Check, 
  Edit2, 
  ArrowUpRight,
  Info,
  Layers,
  Code,
  Menu
} from 'lucide-react';

const API_BASE = 'http://localhost:8085/api';

// Reusable TiltCard component with cursor spotlight & 3D tilt
function TiltCard({ children, className = '', ...props }) {
  const cardRef = useRef(null);

  const handleMouseMove = (e) => {
    const card = cardRef.current;
    if (!card) return;

    const rect = card.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;

    const centerX = rect.width / 2;
    const centerY = rect.height / 2;
    const rotateX = ((centerY - y) / centerY) * 6; // max 6 degrees
    const rotateY = ((x - centerX) / centerX) * 6;

    card.style.setProperty('--mouse-x', `${x}px`);
    card.style.setProperty('--mouse-y', `${y}px`);
    card.style.transform = `perspective(1000px) rotateX(${rotateX}deg) rotateY(${rotateY}deg)`;
  };

  const handleMouseLeave = () => {
    const card = cardRef.current;
    if (!card) return;
    card.style.transform = 'perspective(1000px) rotateX(0deg) rotateY(0deg)';
  };

  return (
    <div
      ref={cardRef}
      className={`tilt-card-container ${className}`}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      {...props}
    >
      <div className="tilt-card-glow" />
      {children}
    </div>
  );
}

export default function App() {
  // Navigation & Drawer
  const [activeTab, setActiveTab] = useState('chat'); // 'chat', 'faqs', 'settings'
  const [sidebarOpen, setSidebarOpen] = useState(false);

  // Chat State
  const [sessions, setSessions] = useState([
    { id: 'session-default', title: 'General Inquiries' }
  ]);
  const [currentSessionId, setCurrentSessionId] = useState('session-default');
  const [messages, setMessages] = useState([]);
  const [inputValue, setInputValue] = useState('');
  const [isTyping, setIsTyping] = useState(false);

  // FAQ Database State
  const [faqs, setFaqs] = useState([]);
  const [showFaqModal, setShowFaqModal] = useState(false);
  const [editingFaq, setEditingFaq] = useState(null); // null if new, Faq object if editing
  const [faqQuestion, setFaqQuestion] = useState('');
  const [faqAnswer, setFaqAnswer] = useState('');
  const [faqCategory, setFaqCategory] = useState('');

  // Settings State (loaded from localStorage or defaults)
  const [settings, setSettings] = useState(() => {
    const saved = localStorage.getItem('chatbot_settings');
    return saved ? JSON.parse(saved) : {
      provider: 'local', // 'local', 'openai', 'ollama'
      apiKey: '',
      modelName: '',
      baseUrl: 'http://localhost:11434'
    };
  });

  // Training States
  const [isTraining, setIsTraining] = useState(false);
  const [trainingStatus, setTrainingStatus] = useState('');

  const messagesEndRef = useRef(null);

  // Save settings to localStorage on change
  useEffect(() => {
    localStorage.setItem('chatbot_settings', JSON.stringify(settings));
  }, [settings]);

  // Load FAQs and history on startup
  useEffect(() => {
    fetchFaqs();
    loadSessionHistory(currentSessionId);
  }, []);

  // Scroll to bottom on new messages
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isTyping]);

  // API Call: Fetch FAQ List
  const fetchFaqs = async () => {
    try {
      const res = await fetch(`${API_BASE}/faqs`);
      if (res.ok) {
        const data = await res.json();
        setFaqs(data);
      }
    } catch (err) {
      console.error('Failed to fetch FAQs:', err);
    }
  };

  // API Call: Load Chat Session History
  const loadSessionHistory = async (sessionId) => {
    try {
      const res = await fetch(`${API_BASE}/chat/history/${sessionId}`);
      if (res.ok) {
        const data = await res.json();
        setMessages(data.map(m => ({
          role: m.role,
          content: m.content,
          timestamp: m.timestamp,
          source: m.role === 'assistant' ? 'Database/History' : null
        })));
      }
    } catch (err) {
      console.error('Failed to load chat history:', err);
    }
  };

  // API Call: Send Chat Message
  const handleSendMessage = async (textToSend) => {
    const text = textToSend || inputValue;
    if (!text.trim()) return;

    if (!textToSend) setInputValue('');

    // Append user message immediately
    const userMsg = {
      role: 'user',
      content: text,
      timestamp: Date.now()
    };
    setMessages(prev => [...prev, userMsg]);
    setIsTyping(true);

    try {
      const response = await fetch(`${API_BASE}/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: text,
          sessionId: currentSessionId,
          provider: settings.provider,
          apiKey: settings.apiKey,
          modelName: settings.modelName,
          baseUrl: settings.baseUrl
        })
      });

      if (response.ok) {
        const data = await response.json();
        const botMsg = {
          role: 'assistant',
          content: data.response,
          timestamp: Date.now(),
          intent: data.intent,
          confidence: data.confidence,
          source: data.source,
          retrievedFaqs: data.retrievedFaqs
        };
        setMessages(prev => [...prev, botMsg]);
      } else {
        throw new Error('Server returned error status');
      }
    } catch (err) {
      console.error('Failed to get chat response:', err);
      const errorMsg = {
        role: 'assistant',
        content: `Sorry, I encountered an error communicating with the backend. Please ensure the Spring Boot server is running on port 8085.\n\nDetails: ${err.message}`,
        timestamp: Date.now(),
        source: 'System Error'
      };
      setMessages(prev => [...prev, errorMsg]);
    } finally {
      setIsTyping(false);
    }
  };

  // API Call: Create or Update FAQ
  const handleSaveFaq = async (e) => {
    e.preventDefault();
    if (!faqQuestion.trim() || !faqAnswer.trim()) return;

    const faqData = {
      question: faqQuestion,
      answer: faqAnswer,
      category: faqCategory || 'General'
    };

    try {
      let res;
      if (editingFaq) {
        res = await fetch(`${API_BASE}/faqs/${editingFaq.id}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(faqData)
        });
      } else {
        res = await fetch(`${API_BASE}/faqs`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(faqData)
        });
      }

      if (res.ok) {
        fetchFaqs();
        setShowFaqModal(false);
        setEditingFaq(null);
        setFaqQuestion('');
        setFaqAnswer('');
        setFaqCategory('');
        
        // Notify training success since backend auto-trains on CRUD
        setTrainingStatus('Chatbot updated and re-trained!');
        setTimeout(() => setTrainingStatus(''), 4000);
      }
    } catch (err) {
      console.error('Failed to save FAQ:', err);
    }
  };

  // API Call: Delete FAQ
  const handleDeleteFaq = async (id) => {
    if (!confirm('Are you sure you want to delete this FAQ?')) return;
    try {
      const res = await fetch(`${API_BASE}/faqs/${id}`, {
        method: 'DELETE'
      });
      if (res.ok) {
        fetchFaqs();
        setTrainingStatus('FAQ deleted. Chatbot re-indexed!');
        setTimeout(() => setTrainingStatus(''), 4000);
      }
    } catch (err) {
      console.error('Failed to delete FAQ:', err);
    }
  };

  // API Call: Manual Model Train
  const handleTrainModel = async () => {
    setIsTraining(true);
    setTrainingStatus('Training NLP models & compiling embeddings...');
    try {
      const res = await fetch(`${API_BASE}/faqs/train`, { method: 'POST' });
      if (res.ok) {
        setTrainingStatus('Training completed successfully!');
      } else {
        setTrainingStatus('Training failed. See server logs.');
      }
    } catch (err) {
      setTrainingStatus(`Error training: ${err.message}`);
    } finally {
      setIsTraining(false);
      setTimeout(() => setTrainingStatus(''), 5000);
    }
  };

  // Session Management
  const handleCreateNewSession = () => {
    const id = `session-${Math.random().toString(36).substring(2, 11)}`;
    const newSession = {
      id,
      title: `Conversation ${sessions.length + 1}`
    };
    setSessions(prev => [newSession, ...prev]);
    setCurrentSessionId(id);
    setMessages([]);
    setSidebarOpen(false);
  };

  const handleDeleteSession = async (id, e) => {
    e.stopPropagation();
    try {
      await fetch(`${API_BASE}/chat/session/${id}`, { method: 'DELETE' });
      
      const updated = sessions.filter(s => s.id !== id);
      setSessions(updated);
      
      if (currentSessionId === id) {
        if (updated.length > 0) {
          setCurrentSessionId(updated[0].id);
          loadSessionHistory(updated[0].id);
        } else {
          const defaultSession = { id: 'session-default', title: 'General Inquiries' };
          setSessions([defaultSession]);
          setCurrentSessionId('session-default');
          setMessages([]);
        }
      }
    } catch (err) {
      console.error('Failed to clear session:', err);
    }
  };

  const handleSelectSession = (id) => {
    setCurrentSessionId(id);
    loadSessionHistory(id);
    setSidebarOpen(false);
  };

  // Modals
  const openEditModal = (faq) => {
    setEditingFaq(faq);
    setFaqQuestion(faq.question);
    setFaqAnswer(faq.answer);
    setFaqCategory(faq.category);
    setShowFaqModal(true);
  };

  const openNewModal = () => {
    setEditingFaq(null);
    setFaqQuestion('');
    setFaqAnswer('');
    setFaqCategory('');
    setShowFaqModal(true);
  };

  const formatTime = (timestamp) => {
    const date = new Date(timestamp);
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  };

  // Dynamic values helper
  const getActiveProviderName = () => {
    switch (settings.provider) {
      case 'openai': return 'OpenAI GPT-4o-Mini';
      case 'ollama': return 'Local Ollama';
      default: return 'Local Hybrid Core';
    }
  };

  const tabs = [
    { id: 'chat', label: 'Chat Sandbox', icon: MessageSquare },
    { id: 'faqs', label: 'FAQ Management', icon: Database },
    { id: 'settings', label: 'AI Engine Settings', icon: Sliders }
  ];

  return (
    <div className="app-container">
      {/* Background orbs */}
      <div className="glow-orbs">
        <div className="orb orb-1"></div>
        <div className="orb orb-2"></div>
        <div className="orb orb-3"></div>
      </div>

      {/* Mobile Sidebar Backdrop Overlay */}
      {sidebarOpen && (
        <div className="sidebar-backdrop" onClick={() => setSidebarOpen(false)} />
      )}

      {/* Sidebar - Matte, clean, structured */}
      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`}>
        <div className="sidebar-header">
          <div className="logo-icon">
            <Bot size={16} strokeWidth={2.5} />
          </div>
          <h1 className="logo-text">CognitiveBot</h1>
          <button className="mobile-close-btn" onClick={() => setSidebarOpen(false)}>
            <X size={16} />
          </button>
        </div>

        <button className="new-chat-btn" onClick={handleCreateNewSession}>
          <Plus size={15} />
          New Conversation
        </button>

        <div className="session-list">
          <AnimatePresence initial={false}>
            {sessions.map(s => (
              <motion.div 
                key={s.id} 
                layout
                initial={{ opacity: 0, y: 5 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, scale: 0.95 }}
                transition={{ duration: 0.15 }}
                className={`session-item ${currentSessionId === s.id ? 'active' : ''}`}
                onClick={() => handleSelectSession(s.id)}
              >
                <span className="session-title">{s.title}</span>
                <button className="session-delete-btn" onClick={(e) => handleDeleteSession(s.id, e)}>
                  <Trash2 size={13} />
                </button>
              </motion.div>
            ))}
          </AnimatePresence>
        </div>

        {/* Sidebar Navigation - Framer-motion active highlights */}
        <div className="sidebar-footer">
          {tabs.map(tab => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <div 
                key={tab.id}
                className={`nav-item ${isActive ? 'active' : ''}`}
                onClick={() => {
                  setActiveTab(tab.id);
                  setSidebarOpen(false);
                }}
              >
                {isActive && (
                  <motion.div
                    layoutId="activeTabBackground"
                    style={{
                      position: 'absolute',
                      inset: 0,
                      borderRadius: '6px',
                      background: 'rgba(255, 255, 255, 0.03)',
                      border: '1px solid rgba(255, 255, 255, 0.05)',
                      zIndex: 0
                    }}
                    transition={{ type: 'spring', stiffness: 350, damping: 28 }}
                  />
                )}
                <Icon size={15} style={{ zIndex: 1, position: 'relative' }} />
                <span style={{ zIndex: 1, position: 'relative' }}>{tab.label}</span>
              </div>
            );
          })}
        </div>
      </aside>

      {/* Main Panel */}
      <main className="main-content">
        <header className="main-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
            <button className="mobile-menu-toggle" onClick={() => setSidebarOpen(!sidebarOpen)}>
              <Menu size={18} />
            </button>
            <div className="header-status">
              <span className="status-dot"></span>
              <span className="status-text">Cognitive Core Live</span>
            </div>
          </div>
          <div className="provider-pill">
            {getActiveProviderName()}
          </div>
        </header>

        <AnimatePresence mode="wait">
          {/* Tab 1: Chat Sandbox */}
          {activeTab === 'chat' && (
            <motion.div 
              key="chat"
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              transition={{ duration: 0.25 }}
              className="chat-container"
            >
              <div className="message-list">
                {messages.length === 0 ? (
                  <motion.div 
                    initial="hidden"
                    animate="visible"
                    variants={{
                      hidden: { opacity: 0 },
                      visible: {
                        opacity: 1,
                        transition: { staggerChildren: 0.08 }
                      }
                    }}
                    className="empty-chat"
                  >
                    <motion.div 
                      variants={{ hidden: { scale: 0.8, opacity: 0 }, visible: { scale: 1, opacity: 1 } }}
                      className="empty-chat-icon"
                    >
                      <Sparkles size={20} />
                    </motion.div>
                    
                    <motion.h2 
                      variants={{ hidden: { y: 10, opacity: 0 }, visible: { y: 0, opacity: 1 } }}
                      className="empty-chat-title"
                    >
                      AI Cognitive Assistant
                    </motion.h2>
                    
                    <motion.p 
                      variants={{ hidden: { y: 10, opacity: 0 }, visible: { y: 0, opacity: 1 } }}
                      className="empty-chat-subtitle"
                    >
                      Trained locally with Natural Language Processing and Hybrid Vector RAG. Select a suggestion or type in the bar below.
                    </motion.p>
                    
                    <motion.div 
                      variants={{ hidden: { y: 10, opacity: 0 }, visible: { y: 0, opacity: 1 } }}
                      className="suggestion-chips"
                    >
                      <button 
                        className="suggestion-chip" 
                        onClick={() => handleSendMessage("What is your return policy?")}
                      >
                        <RefreshCw size={14} />
                        <span>Return Policy Details</span>
                        <ArrowUpRight size={13} style={{ marginLeft: 'auto' }} />
                      </button>
                      <button 
                        className="suggestion-chip" 
                        onClick={() => handleSendMessage("How can I contact support?")}
                      >
                        <HelpCircle size={14} />
                        <span>Contact Support Helpline</span>
                        <ArrowUpRight size={13} style={{ marginLeft: 'auto' }} />
                      </button>
                      <button 
                        className="suggestion-chip" 
                        onClick={() => handleSendMessage("What technology do you use?")}
                      >
                        <Code size={14} />
                        <span>Backend & Frontend Stack</span>
                        <ArrowUpRight size={13} style={{ marginLeft: 'auto' }} />
                      </button>
                      <button 
                        className="suggestion-chip" 
                        onClick={() => handleSendMessage("What is Retrieval-Augmented Generation (RAG)?")}
                      >
                        <Layers size={14} />
                        <span>What is Hybrid RAG?</span>
                        <ArrowUpRight size={13} style={{ marginLeft: 'auto' }} />
                      </button>
                    </motion.div>
                  </motion.div>
                ) : (
                  messages.map((m, idx) => (
                    <motion.div 
                      key={idx} 
                      initial={{ opacity: 0, y: 10 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ type: "spring", stiffness: 380, damping: 28 }}
                      className={`message-wrapper ${m.role}`}
                    >
                      <div className={`avatar ${m.role === 'user' ? 'user' : 'bot'}`}>
                        {m.role === 'user' ? <User size={14} /> : <Bot size={14} />}
                      </div>
                      <div className="message-bubble">
                        <div style={{ whiteSpace: 'pre-wrap' }}>{m.content}</div>
                        
                        {m.role === 'assistant' && (m.source || m.intent) && (
                          <div className="message-meta">
                            <span>{formatTime(m.timestamp)}</span>
                            {m.source && <span className="source-tag">{m.source}</span>}
                            {m.intent && (
                              <span className="intent-tag">
                                Intent: {m.intent} ({m.confidence ? (m.confidence * 100).toFixed(0) : '0'}%)
                              </span>
                            )}
                          </div>
                        )}

                        {m.role === 'assistant' && m.retrievedFaqs && m.retrievedFaqs.length > 0 && (
                          <div className="referenced-faqs">
                            <div className="referenced-faq-title">References Match:</div>
                            {m.retrievedFaqs.slice(0, 2).map((ref, rIdx) => (
                              <div key={rIdx} className="referenced-faq-item">
                                <BookOpen size={11} style={{ marginRight: '4px' }} />
                                {ref.question} ({(ref.similarityScore * 100).toFixed(0)}% match)
                              </div>
                            ))}
                          </div>
                        )}
                      </div>
                    </motion.div>
                  ))
                )}
                {isTyping && (
                  <div className="typing-indicator">
                    <div className="typing-dot"></div>
                    <div className="typing-dot"></div>
                    <div className="typing-dot"></div>
                  </div>
                )}
                <div ref={messagesEndRef} />
              </div>

              {/* Chat Input Area */}
              <div className="chat-input-container">
                <div className="input-box-wrapper">
                  <textarea
                    className="chat-input"
                    placeholder="Ask a question or enter details..."
                    value={inputValue}
                    onChange={(e) => setInputValue(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && !e.shiftKey) {
                        e.preventDefault();
                        handleSendMessage();
                      }
                    }}
                  />
                  <div className="chat-input-actions">
                    <button className="icon-btn" title="Voice Input (Feature Mocked)">
                      <Mic size={15} />
                    </button>
                    <button className="send-btn" onClick={() => handleSendMessage()}>
                      <Send size={13} />
                    </button>
                  </div>
                </div>
                <div className="input-disclaimer">
                  CognitiveBot utilizes hybrid OpenNLP & vector matching. AI responses can be augmented via OpenAI/Ollama APIs.
                </div>
              </div>
            </motion.div>
          )}

          {/* Tab 2: FAQ Management */}
          {activeTab === 'faqs' && (
            <motion.div 
              key="faqs"
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              transition={{ duration: 0.25 }}
              className="panel-container"
            >
              <div className="panel-header">
                <div className="panel-title-area">
                  <h2 className="panel-title">FAQ Database Management</h2>
                  <p className="panel-subtitle">View, add, edit, and delete questions inside the vectors knowledge base.</p>
                </div>
                <div style={{ display: 'flex', gap: '12px' }}>
                  <button className="btn-secondary" onClick={handleTrainModel} disabled={isTraining}>
                    <RefreshCw size={14} className={isTraining ? 'animate-spin' : ''} />
                    {isTraining ? 'Training Model...' : 'Force Re-Train'}
                  </button>
                  <button className="btn-primary" onClick={openNewModal}>
                    <Plus size={14} />
                    Add New FAQ
                  </button>
                </div>
              </div>

              {trainingStatus && (
                <div className="training-status-box">
                  <Info size={16} className="training-status-icon" />
                  <span>{trainingStatus}</span>
                </div>
              )}

              <div className="faqs-grid">
                {faqs.length === 0 ? (
                  <div style={{ gridColumn: '1/-1', textAlign: 'center', padding: '40px', color: 'var(--text-muted)' }}>
                    No FAQs in the database. Add some using the button above!
                  </div>
                ) : (
                  faqs.map(faq => (
                    <TiltCard key={faq.id}>
                      <div className="faq-card">
                        <div className="faq-card-content">
                          <span className="faq-card-tag">{faq.category}</span>
                          <h3 className="faq-card-question">{faq.question}</h3>
                          <p className="faq-card-answer">{faq.answer}</p>
                        </div>
                        <div className="faq-card-actions">
                          <button className="action-btn-edit" onClick={() => openEditModal(faq)}>
                            <Edit2 size={12} style={{ marginRight: '4px', display: 'inline' }} />
                            Edit
                          </button>
                          <button className="action-btn-danger" onClick={() => handleDeleteFaq(faq.id)}>
                            <Trash2 size={12} style={{ marginRight: '4px', display: 'inline' }} />
                            Delete
                          </button>
                        </div>
                      </div>
                    </TiltCard>
                  ))
                )}
              </div>
            </motion.div>
          )}

          {/* Tab 3: Settings */}
          {activeTab === 'settings' && (
            <motion.div 
              key="settings"
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              transition={{ duration: 0.25 }}
              className="panel-container"
            >
              <div className="panel-title-area">
                <h2 className="panel-title">Chatbot Settings</h2>
                <p className="panel-subtitle">Configure NLP models, local model servers, or remote API providers.</p>
              </div>

              <div className="settings-section">
                <h3 className="settings-section-title">AI Language Model Provider</h3>
                
                <div className="provider-cards">
                  <div 
                    className={`provider-card ${settings.provider === 'local' ? 'selected' : ''}`}
                    onClick={() => setSettings(prev => ({ ...prev, provider: 'local' }))}
                  >
                    <div className="provider-card-icon">⚡</div>
                    <div className="provider-card-title">Local Core</div>
                    <small style={{ color: 'var(--text-muted)', fontSize: '0.7rem' }}>100% Offline RAG Match</small>
                  </div>
                  <div 
                    className={`provider-card ${settings.provider === 'ollama' ? 'selected' : ''}`}
                    onClick={() => setSettings(prev => ({ ...prev, provider: 'ollama' }))}
                  >
                    <div className="provider-card-icon">🦙</div>
                    <div className="provider-card-title">Ollama</div>
                    <small style={{ color: 'var(--text-muted)', fontSize: '0.7rem' }}>Local LLM Integration</small>
                  </div>
                  <div 
                    className={`provider-card ${settings.provider === 'openai' ? 'selected' : ''}`}
                    onClick={() => setSettings(prev => ({ ...prev, provider: 'openai' }))}
                  >
                    <div className="provider-card-icon">🧠</div>
                    <div className="provider-card-title">OpenAI</div>
                    <small style={{ color: 'var(--text-muted)', fontSize: '0.7rem' }}>Cloud GPT Processing</small>
                  </div>
                </div>

                {settings.provider === 'openai' && (
                  <motion.div 
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    style={{ display: 'flex', flexDirection: 'column', gap: '16px', marginTop: '8px' }}
                  >
                    <div className="form-group">
                      <label className="form-label">OpenAI API Key</label>
                      <input 
                        type="password" 
                        className="form-input" 
                        placeholder="sk-proj-..." 
                        value={settings.apiKey}
                        onChange={(e) => setSettings(prev => ({ ...prev, apiKey: e.target.value }))}
                      />
                    </div>
                    <div className="form-group">
                      <label className="form-label">Model Name</label>
                      <input 
                        type="text" 
                        className="form-input" 
                        placeholder="gpt-4o-mini (default)" 
                        value={settings.modelName}
                        onChange={(e) => setSettings(prev => ({ ...prev, modelName: e.target.value }))}
                      />
                    </div>
                  </motion.div>
                )}

                {settings.provider === 'ollama' && (
                  <motion.div 
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    style={{ display: 'flex', flexDirection: 'column', gap: '16px', marginTop: '8px' }}
                  >
                    <div className="form-group">
                      <label className="form-label">Ollama Host URL</label>
                      <input 
                        type="text" 
                        className="form-input" 
                        placeholder="http://localhost:11434 (default)" 
                        value={settings.baseUrl}
                        onChange={(e) => setSettings(prev => ({ ...prev, baseUrl: e.target.value }))}
                      />
                    </div>
                    <div className="form-group">
                      <label className="form-label">Model Name</label>
                      <input 
                        type="text" 
                        className="form-input" 
                        placeholder="llama3 (default)" 
                        value={settings.modelName}
                        onChange={(e) => setSettings(prev => ({ ...prev, modelName: e.target.value }))}
                      />
                    </div>
                  </motion.div>
                )}

                {settings.provider === 'local' && (
                  <div className="training-status-box" style={{ background: 'rgba(59, 130, 246, 0.02)', borderColor: 'rgba(59, 130, 246, 0.1)', color: '#bfdbfe' }}>
                    <Shield size={16} className="training-status-icon" style={{ color: 'var(--accent-blue)' }} />
                    <span>
                      Local Core mode relies solely on standard NLP intent mapping and exact/semantic matches from the local Vector Database. This requires zero API keys and operates fully offline.
                    </span>
                  </div>
                )}
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </main>

      {/* FAQ Edit/Create Modal */}
      <AnimatePresence>
        {showFaqModal && (
          <motion.div 
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="modal-overlay"
          >
            <motion.form 
              initial={{ scale: 0.95, opacity: 0, y: 10 }}
              animate={{ scale: 1, opacity: 1, y: 0 }}
              exit={{ scale: 0.95, opacity: 0, y: 10 }}
              className="modal-content" 
              onSubmit={handleSaveFaq}
            >
              <h3 className="modal-header-text">
                {editingFaq ? 'Modify FAQ Entry' : 'Add New FAQ Entry'}
              </h3>
              
              <div className="form-group">
                <label className="form-label">Question</label>
                <input 
                  type="text" 
                  className="form-input" 
                  placeholder="e.g. How can I cancel my subscription?" 
                  value={faqQuestion}
                  onChange={(e) => setFaqQuestion(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label">Answer Context</label>
                <textarea 
                  className="form-textarea" 
                  placeholder="Provide a detailed answer. This will be vectorized..." 
                  value={faqAnswer}
                  onChange={(e) => setFaqAnswer(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label">Category</label>
                <input 
                  type="text" 
                  className="form-input" 
                  placeholder="e.g. Subscriptions, Support, General" 
                  value={faqCategory}
                  onChange={(e) => setFaqCategory(e.target.value)}
                />
              </div>

              <div className="modal-footer">
                <button type="button" className="btn-secondary" onClick={() => setShowFaqModal(false)}>
                  <X size={14} />
                  Cancel
                </button>
                <button type="submit" className="btn-primary">
                  <Check size={14} />
                  Save Changes
                </button>
              </div>
            </motion.form>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
