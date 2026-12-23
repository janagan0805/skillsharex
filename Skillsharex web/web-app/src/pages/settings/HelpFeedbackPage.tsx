import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Loader2 } from 'lucide-react';
import { submitFeedback } from '../../api/feedback';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

const FAQS = [
  {
    q: 'How to use SkillShareX?',
    a: 'Explore courses and mentors from Home, collaborate in Community, track your learning roadmap in My Learnings, and manage your skills under Profile.',
  },
  {
    q: 'Is SkillShareX free?',
    a: 'Yes! SkillShareX is a free peer-to-peer skill-sharing and collaboration platform.',
  },
  {
    q: 'How does learning progress work?',
    a: 'Progress is server-computed based solely on topics approved by the course mentor. Submit a completion note to request mentor review.',
  },
  {
    q: "Why didn't I receive my OTP?",
    a: 'Check your spam/junk folder, verify your email spelling, and wait 60 seconds before requesting a new OTP.',
  },
];

export const HelpFeedbackPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();

  const [subject, setSubject] = useState('');
  const [message, setMessage] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!subject.trim() || !message.trim()) {
      showToast('Please enter both subject and message.', 'error');
      return;
    }
    setIsSubmitting(true);
    try {
      const res = await submitFeedback({
        user_id: user?.id,
        subject: subject.trim(),
        message: message.trim(),
      });
      if (res.ok) {
        showToast(res.message || 'Feedback submitted!', 'success');
        setSubject('');
        setMessage('');
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <Link to="/settings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Settings
      </Link>

      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">Help & Feedback</h1>
        <p className="mt-1 text-sm text-app-muted">Find quick answers or send us your feedback.</p>
      </div>

      <section className="space-y-3">
        <h2 className="text-base font-bold text-app-fg">Frequently Asked Questions</h2>
        {FAQS.map((item) => (
          <div key={item.q} className="card p-4">
            <h3 className="text-sm font-bold text-app-fg">{item.q}</h3>
            <p className="mt-1 text-xs leading-relaxed text-app-muted">{item.a}</p>
          </div>
        ))}
      </section>

      <section className="card p-6">
        <h2 className="text-base font-bold text-app-fg">Send Feedback</h2>
        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Subject</label>
            <input
              type="text"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              placeholder="e.g., Feature suggestion or bug report"
              className="input-field"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Message</label>
            <textarea
              rows={4}
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Tell us what you think..."
              className="input-field resize-none"
            />
          </div>
          <button type="submit" disabled={isSubmitting} className="btn-primary w-full py-3">
            {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" />}
            {isSubmitting ? 'Submitting...' : 'Submit Feedback'}
          </button>
        </form>
      </section>
    </div>
  );
};
