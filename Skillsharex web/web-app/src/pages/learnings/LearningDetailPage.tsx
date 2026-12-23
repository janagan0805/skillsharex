import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  Lock,
  MessageCircle,
  Phone,
  Play,
  Send,
  XCircle,
} from 'lucide-react';
import { getLearningDetail, startTopic, submitTopicCompletion } from '../../api/learnings';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { LearningDetail, LearningTopic } from '../../types';
import { Avatar } from '../../components/Avatar';
import { Modal } from '../../components/Modal';
import { ProgressBar, StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, getTelUrl, getWhatsAppUrl, resolveMediaUrl } from '../../utils/format';

export const LearningDetailPage: React.FC = () => {
  const { enrollmentId } = useParams<{ enrollmentId: string }>();
  const eid = Number(enrollmentId || 0);
  const { user } = useAuth();
  const { showToast } = useToast();
  const userId = user?.id || 0;

  const [detail, setDetail] = useState<LearningDetail | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [busyTopicId, setBusyTopicId] = useState<number | null>(null);

  const [submitTopicTarget, setSubmitTopicTarget] = useState<LearningTopic | null>(null);
  const [note, setNote] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const loadDetail = useCallback(async () => {
    if (!userId || !eid) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await getLearningDetail(userId, eid);
      if (res.ok && res.data) {
        setDetail(res.data);
      } else {
        setErrorMsg(res.message || 'Learning roadmap not found.');
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId, eid]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  const handleStartTopic = async (topicId: number) => {
    setBusyTopicId(topicId);
    try {
      const res = await startTopic({ user_id: userId, enrollment_id: eid, topic_id: topicId });
      if (res.ok) {
        showToast('Topic started!', 'success');
        await loadDetail();
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyTopicId(null);
    }
  };

  const handleSubmitCompletion = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!submitTopicTarget) return;
    setIsSubmitting(true);
    try {
      const res = await submitTopicCompletion({
        user_id: userId,
        enrollment_id: eid,
        topic_id: submitTopicTarget.topic_id,
        note: note.trim(),
      });
      if (res.ok) {
        showToast('Submitted for mentor approval!', 'success');
        setSubmitTopicTarget(null);
        setNote('');
        await loadDetail();
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsSubmitting(false);
    }
  };

  if (isLoading) return <Spinner fullScreen label="Loading learning roadmap..." />;

  if (errorMsg || !detail) {
    return (
      <div className="space-y-4">
        <Link to="/learnings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary">
          <ArrowLeft className="h-4 w-4" /> Back to My Learnings
        </Link>
        <EmptyState icon={Clock} title="Roadmap unavailable" description={errorMsg || 'Not found.'} />
      </div>
    );
  }

  const coverUrl = resolveMediaUrl(detail.cover_image);
  const waUrl = getWhatsAppUrl(detail.mentor_phone);
  const telUrl = getTelUrl(detail.mentor_phone);

  return (
    <div className="space-y-6">
      <Link to="/learnings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to My Learnings
      </Link>

      {/* Summary Header */}
      <div className="card overflow-hidden">
        <div className="grid gap-5 p-6 md:grid-cols-3 md:items-center">
          <div className="flex gap-4 md:col-span-2">
            {coverUrl && (
              <img
                src={coverUrl}
                alt={detail.course_name}
                className="hidden h-24 w-32 shrink-0 rounded-xl object-cover sm:block"
              />
            )}
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center gap-2">
                {detail.category && (
                  <span className="rounded-full bg-primary-container px-2.5 py-0.5 text-xs font-semibold text-primary-container-fg">
                    {detail.category}
                  </span>
                )}
                <StatusBadge status={detail.learning_status} />
              </div>
              <h1 className="mt-2 text-2xl font-extrabold text-app-fg">{detail.course_name}</h1>
              <p className="mt-1 line-clamp-2 text-sm text-app-muted">{detail.overview}</p>

              <div className="mt-3 flex flex-wrap items-center gap-3">
                <Link to={`/mentors/${detail.mentor_id}`} className="inline-flex items-center gap-2 text-xs font-semibold text-app-fg hover:text-primary">
                  <Avatar src={detail.mentor_image} name={detail.mentor_name} size="xs" online={detail.mentor_online_status === 'online'} />
                  {detail.mentor_name}
                </Link>
                {waUrl && (
                  <a href={waUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs font-semibold text-emerald-600 hover:underline dark:text-emerald-400">
                    <MessageCircle className="h-3.5 w-3.5" /> WhatsApp
                  </a>
                )}
                {telUrl && (
                  <a href={telUrl} className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
                    <Phone className="h-3.5 w-3.5" /> Call
                  </a>
                )}
              </div>
            </div>
          </div>

          <div className="rounded-2xl bg-app-surface-variant/60 p-4">
            <div className="mb-1.5 flex items-center justify-between text-sm">
              <span className="font-semibold text-app-fg">Verified Progress</span>
              <span className="text-lg font-extrabold text-primary">
                {Math.round(detail.progress_percentage)}%
              </span>
            </div>
            <ProgressBar value={detail.progress_percentage} height="h-2.5" />
            <p className="mt-2 text-xs text-app-muted">
              {detail.completed_topics} approved · {detail.awaiting_topics} awaiting · {detail.remaining_topics} remaining
            </p>
          </div>
        </div>
      </div>

      {/* Topic Roadmap */}
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-3 lg:col-span-2">
          <h2 className="text-lg font-bold text-app-fg">Learning Roadmap</h2>
          {detail.topics.length === 0 ? (
            <EmptyState
              icon={Clock}
              title="No syllabus topics yet"
              description="Open the course overview page to load the structured syllabus topics first."
              action={
                <Link to={`/courses/${detail.course_id}`} className="btn-primary">
                  Open Course Details
                </Link>
              }
            />
          ) : (
            detail.topics.map((topic) => {
              const Icon =
                topic.status === 'completed'
                  ? CheckCircle2
                  : topic.status === 'awaiting_approval'
                  ? Clock
                  : topic.status === 'rejected'
                  ? XCircle
                  : topic.is_locked
                  ? Lock
                  : Play;

              const iconColor =
                topic.status === 'completed'
                  ? 'text-emerald-500'
                  : topic.status === 'awaiting_approval'
                  ? 'text-amber-500'
                  : topic.status === 'rejected'
                  ? 'text-red-500'
                  : topic.is_locked
                  ? 'text-app-outline'
                  : 'text-primary';

              return (
                <div
                  key={topic.topic_id}
                  className={`card p-4 ${topic.is_locked ? 'opacity-70' : ''}`}
                >
                  <div className="flex items-start gap-3">
                    <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-app-surface-variant">
                      <Icon className={`h-4 w-4 ${iconColor}`} />
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <h3 className="text-sm font-bold text-app-fg">
                          {topic.topic_order}. {topic.topic_title}
                        </h3>
                        <StatusBadge status={topic.status} />
                      </div>
                      <p className="mt-1 text-xs leading-relaxed text-app-muted">
                        {topic.topic_description}
                      </p>

                      {topic.submission_note && (
                        <p className="mt-2 rounded-lg bg-app-surface-variant/60 px-3 py-1.5 text-xs text-app-fg">
                          <span className="font-semibold">Your note:</span> {topic.submission_note}
                        </p>
                      )}

                      {topic.rejection_reason && (
                        <p className="mt-2 rounded-lg bg-app-error-container px-3 py-1.5 text-xs text-app-error-container-fg">
                          <span className="font-semibold">Mentor feedback:</span> {topic.rejection_reason}
                        </p>
                      )}

                      {topic.approved_at && (
                        <p className="mt-2 text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
                          Approved {formatTimestamp(topic.approved_at)}
                        </p>
                      )}

                      {!topic.is_locked && (
                        <div className="mt-3 flex flex-wrap gap-2">
                          {(topic.status === 'not_started' || topic.status === 'rejected') && (
                            <button
                              type="button"
                              disabled={busyTopicId === topic.topic_id}
                              onClick={() => handleStartTopic(topic.topic_id)}
                              className="btn-secondary py-1.5 text-xs"
                            >
                              <Play className="h-3.5 w-3.5" />
                              {busyTopicId === topic.topic_id ? 'Starting...' : 'Start Topic'}
                            </button>
                          )}
                          {(topic.status === 'not_started' ||
                            topic.status === 'in_progress' ||
                            topic.status === 'rejected') && (
                            <button
                              type="button"
                              onClick={() => {
                                setSubmitTopicTarget(topic);
                                setNote(topic.submission_note || '');
                              }}
                              className="btn-primary py-1.5 text-xs"
                            >
                              <Send className="h-3.5 w-3.5" />
                              Submit for Approval
                            </button>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>

        {/* Enrollment Activity */}
        <div className="space-y-3">
          <h2 className="text-lg font-bold text-app-fg">Activity Timeline</h2>
          {detail.activities.length === 0 ? (
            <div className="card p-5 text-sm text-app-muted">No activities recorded yet.</div>
          ) : (
            <div className="card divide-y divide-app-border">
              {detail.activities.map((act) => (
                <div key={act.id} className="p-3.5">
                  <p className="text-xs font-bold text-app-fg">{act.activity_title}</p>
                  {act.activity_description && (
                    <p className="mt-0.5 text-xs text-app-muted">{act.activity_description}</p>
                  )}
                  <p className="mt-1 text-[11px] text-app-muted">{formatTimestamp(act.created_at)}</p>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Submit Completion Modal */}
      <Modal
        open={Boolean(submitTopicTarget)}
        onClose={() => !isSubmitting && setSubmitTopicTarget(null)}
        title="Submit Topic Completion"
      >
        <form onSubmit={handleSubmitCompletion} className="space-y-4">
          <p className="text-sm text-app-muted">
            Submit <strong className="text-app-fg">{submitTopicTarget?.topic_title}</strong> to{' '}
            <strong className="text-app-fg">{detail.mentor_name}</strong> for review. Progress
            updates only after mentor approval.
          </p>
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">
              Completion Note (optional, max 500 chars)
            </label>
            <textarea
              rows={4}
              maxLength={500}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="Summarize what you practiced or link your work..."
              className="input-field resize-none"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setSubmitTopicTarget(null)}
              disabled={isSubmitting}
              className="btn-secondary"
            >
              Cancel
            </button>
            <button type="submit" disabled={isSubmitting} className="btn-primary">
              {isSubmitting ? 'Submitting...' : 'Send to Mentor'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
