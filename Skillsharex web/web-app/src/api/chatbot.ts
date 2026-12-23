import { apiClient } from './client';
import type { NavigationActionPayload } from '../types';

export interface ChatbotApiResponse {
  success: boolean;
  answer: string;
  navigation_action: NavigationActionPayload | null;
  message: string;
}

export async function sendChatbotMessage(payload: {
  message: string;
  user_id?: number;
  language?: 'auto' | 'en-IN' | 'ta-IN';
}): Promise<ChatbotApiResponse> {
  const { data } = await apiClient.post('/api/chatbot/chat.php', {
    message: payload.message,
    user_id: payload.user_id,
    language: payload.language || 'auto',
  });
  const record = (data || {}) as Record<string, unknown>;
  const navRaw = record.navigation_action as NavigationActionPayload | null | undefined;
  const navAction =
    navRaw && navRaw.action && navRaw.action !== 'none' && navRaw.action !== 'open_sessions'
      ? navRaw
      : null;

  return {
    success: Boolean(record.success),
    answer: typeof record.answer === 'string' ? record.answer : '',
    navigation_action: navAction,
    message: typeof record.message === 'string' ? record.message : '',
  };
}
