import React, { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ExternalLink, Loader2, Mic, MicOff, Send, Sparkles, Volume2, VolumeX } from 'lucide-react';
import { sendChatbotMessage } from '../../api/chatbot';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import type { ChatbotMessage, NavigationActionPayload } from '../../types';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  start: () => void;
  stop: () => void;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionInstance;

function resolveNavigationRoute(action: NavigationActionPayload): string | null {
  const tid = action.target_id;
  switch (action.action.toLowerCase().trim()) {
    case 'open_home':
    case 'open_courses':
      return '/';
    case 'open_profile':
    case 'open_reviews':
      return '/profile';
    case 'open_edit_profile':
      return '/profile/edit';
    case 'open_my_learnings':
      return '/learnings';
    case 'open_mentors':
      return '/mentors';
    case 'open_community':
      return '/community';
    case 'open_notifications':
      return '/notifications';
    case 'open_settings':
      return '/settings';
    case 'open_mentor_approvals':
      return '/mentor-approvals';
    case 'open_course_details':
      return tid && tid > 0 ? `/courses/${tid}` : null;
    case 'open_mentor_details':
      return tid && tid > 0 ? `/mentors/${tid}` : null;
    case 'open_learning_detail':
      return tid && tid > 0 ? `/learnings/${tid}` : null;
    default:
      // Intentionally excludes discontinued open_sessions and unknown routes
      return null;
  }
}

export const AssistantPage: React.FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [language, setLanguage] = useState<'en-IN' | 'ta-IN'>('en-IN');
  const [messages, setMessages] = useState<ChatbotMessage[]>([
    {
      id: 'greeting',
      text: `Hi ${user?.full_name || 'there'}! I'm SkillShareX AI. Ask me about your enrolled courses, progress, mentors, or say "Open My Learnings" — in English or Tamil.`,
      isUser: false,
      timestamp: new Date().toISOString(),
    },
  ]);
  const [input, setInput] = useState('');
  const [isSending, setIsSending] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [speakReplies, setSpeakReplies] = useState(false);

  const bottomRef = useRef<HTMLDivElement | null>(null);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);

  const speechCtor =
    typeof window !== 'undefined'
      ? ((window as unknown as Record<string, SpeechRecognitionCtor | undefined>).SpeechRecognition ||
          (window as unknown as Record<string, SpeechRecognitionCtor | undefined>).webkitSpeechRecognition)
      : undefined;

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isSending]);

  const speakText = (text: string) => {
    if (!speakReplies || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = language;
    window.speechSynthesis.speak(utter);
  };

  const handleSend = async (explicitText?: string, fromVoice = false) => {
    const text = (explicitText ?? input).trim();
    if (!text || isSending) return;

    const userMsg: ChatbotMessage = {
      id: `u-${Date.now()}`,
      text,
      isUser: true,
      timestamp: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, userMsg]);
    if (!explicitText) setInput('');
    setIsSending(true);

    try {
      const res = await sendChatbotMessage({
        message: text,
        user_id: user?.id,
        language: fromVoice ? language : 'auto',
      });

      if (res.success && res.answer) {
        setMessages((prev) => [
          ...prev,
          {
            id: `a-${Date.now()}`,
            text: res.answer,
            isUser: false,
            navigationAction: res.navigation_action,
            timestamp: new Date().toISOString(),
          },
        ]);
        speakText(res.answer);
      } else {
        setMessages((prev) => [
          ...prev,
          {
            id: `e-${Date.now()}`,
            text: res.message || 'Unable to get a response right now.',
            isUser: false,
            isError: true,
            timestamp: new Date().toISOString(),
          },
        ]);
      }
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: `e-${Date.now()}`,
          text: extractErrorMessage(err),
          isUser: false,
          isError: true,
          timestamp: new Date().toISOString(),
        },
      ]);
    } finally {
      setIsSending(false);
    }
  };

  const toggleVoice = () => {
    if (!speechCtor) return;
    if (isListening) {
      recognitionRef.current?.stop();
      setIsListening(false);
      return;
    }

    const rec = new speechCtor();
    rec.lang = language;
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript?.trim();
      if (transcript) {
        handleSend(transcript, true);
      }
    };
    rec.onerror = () => setIsListening(false);
    rec.onend = () => setIsListening(false);

    recognitionRef.current = rec;
    setIsListening(true);
    rec.start();
  };

  const QUICK_PROMPTS = [
    'Show my enrolled courses',
    'Which mentors are online?',
    'Open My Learnings',
    'Any pending topic approvals?',
  ];

  return (
    <div className="mx-auto flex h-[calc(100vh-11rem)] max-w-3xl flex-col lg:h-[calc(100vh-7rem)]">
      {/* Header */}
      <div className="card mb-4 flex flex-wrap items-center justify-between gap-3 px-5 py-3.5">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#0285FF] text-white">
            <Sparkles className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-base font-extrabold text-app-fg">SkillShareX AI Assistant</h1>
            <p className="text-xs text-app-muted">Powered by Google Gemini (server-side)</p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <select
            value={language}
            onChange={(e) => setLanguage(e.target.value as 'en-IN' | 'ta-IN')}
            className="input-field w-auto py-1.5 text-xs font-semibold"
          >
            <option value="en-IN">English</option>
            <option value="ta-IN">தமிழ் (Tamil)</option>
          </select>
          <button
            type="button"
            onClick={() => setSpeakReplies((v) => !v)}
            className={`rounded-xl border p-2 transition ${
              speakReplies
                ? 'border-primary bg-primary-container text-primary'
                : 'border-app-border text-app-muted hover:text-app-fg'
            }`}
            title={speakReplies ? 'Mute spoken replies' : 'Read replies aloud'}
          >
            {speakReplies ? <Volume2 className="h-4 w-4" /> : <VolumeX className="h-4 w-4" />}
          </button>
        </div>
      </div>

      {/* Messages */}
      <div className="card flex-1 space-y-4 overflow-y-auto p-5">
        {messages.map((msg) => {
          const targetRoute = msg.navigationAction
            ? resolveNavigationRoute(msg.navigationAction)
            : null;
          return (
            <div
              key={msg.id}
              className={`flex flex-col ${msg.isUser ? 'items-end' : 'items-start'}`}
            >
              <div
                className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                  msg.isUser
                    ? 'rounded-br-md bg-[#544DCA] text-white'
                    : msg.isError
                    ? 'rounded-bl-md border border-red-200 bg-app-error-container text-app-error-container-fg dark:border-red-900'
                    : 'rounded-bl-md bg-app-surface-variant text-app-fg'
                }`}
              >
                <p className="whitespace-pre-line">{msg.text}</p>
              </div>
              {targetRoute && msg.navigationAction && (
                <button
                  type="button"
                  onClick={() => navigate(targetRoute)}
                  className="mt-2 inline-flex items-center gap-1.5 rounded-full bg-primary-container px-3.5 py-1.5 text-xs font-semibold text-primary transition hover:opacity-90"
                >
                  <ExternalLink className="h-3.5 w-3.5" />
                  Open {msg.navigationAction.label}
                </button>
              )}
            </div>
          );
        })}

        {isSending && (
          <div className="flex items-start">
            <div className="inline-flex items-center gap-2 rounded-2xl rounded-bl-md bg-app-surface-variant px-4 py-3 text-sm text-app-muted">
              <Loader2 className="h-4 w-4 animate-spin text-primary" />
              Thinking...
            </div>
          </div>
        )}
        <div ref={bottomRef} />
      </div>

      {/* Quick Prompts */}
      {messages.length <= 1 && (
        <div className="mt-3 flex gap-2 overflow-x-auto pb-1">
          {QUICK_PROMPTS.map((prompt) => (
            <button
              key={prompt}
              type="button"
              onClick={() => handleSend(prompt)}
              className="shrink-0 rounded-full border border-app-border bg-app-surface px-3.5 py-1.5 text-xs font-medium text-app-fg transition hover:border-primary hover:text-primary"
            >
              {prompt}
            </button>
          ))}
        </div>
      )}

      {/* Input */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          handleSend();
        }}
        className="card mt-3 flex items-center gap-2 p-2.5"
      >
        <input
          type="text"
          maxLength={1000}
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="Ask about your courses, progress, or mentors..."
          disabled={isSending}
          className="flex-1 bg-transparent px-2 py-2 text-sm text-app-fg placeholder:text-app-muted focus:outline-none"
        />
        {speechCtor && (
          <button
            type="button"
            onClick={toggleVoice}
            className={`rounded-xl p-2.5 transition ${
              isListening
                ? 'bg-red-500 text-white'
                : 'bg-app-surface-variant text-app-muted hover:text-primary'
            }`}
            title={isListening ? 'Stop listening' : 'Voice input'}
          >
            {isListening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
          </button>
        )}
        <button
          type="submit"
          disabled={isSending || !input.trim()}
          className="btn-primary px-4 py-2.5"
          aria-label="Send message"
        >
          <Send className="h-4 w-4" />
        </button>
      </form>
    </div>
  );
};
