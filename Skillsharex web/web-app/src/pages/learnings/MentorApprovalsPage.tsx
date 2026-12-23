import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Check, ClipboardCheck, X } from 'lucide-react';
import { getMentorApprovals, reviewTopicCompletion } from '../../api/learnings';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { MentorApprovalItem } from '../../types';
import { Avatar } from '../../components/Avatar';
import { Modal } from '../../components/Modal';
import { StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp } from '../../utils/format';

export const MentorApprovalsPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const mentorId = user?.id || 0;

  const [tab, setTab] = useState<'pending' | 'all'>('pending');
  const [items, setItems] = useState<MentorApprovalItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const [rejectTarget, setRejectTarget] = useState<MentorApprovalItem | null>(null);
  const [reason, setReason] = useState('');

  const loadApprovals = useCallback(async () => {
    if (!mentorId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await getMentorApprovals(mentorId, 'all');
      setItems(list);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [mentorId]);

  useEffect(() => {
    loadApprovals();
  }, [loadApprovals]);

  const handleApprove = async (item: MentorApprovalItem) => {
    setBusyId(item.progress_id);
    try {
      const res = await reviewTopicCompletion({
        mentor_id: mentorId,
        progress_id: item.progress_id,
        action: 'approve',
      });
      if (res.ok) {
        showToast('Topic approved and learner progress updated.', 'success');
        await loadApprovals();
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyId(null);
    }
  };

  const handleReject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rejectTarget) return;
    setBusyId(rejectTarget.progress_id);
    try {
      const res = await reviewTopicCompletion({
        mentor_id: mentorId,
        progress_id: rejectTarget.progress_id,
        action: 'reject',
        rejection_reason: reason.trim(),
      });
      if (res.ok) {
        showToast('Revision requested; learner notified.', 'info');
        setRejectTarget(null);
        setReason('');
        await loadApprovals();
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyId(null);
    }
  };

  const pendingItems = items.filter((i) => i.status === 'awaiting_approval');
  const displayed = tab === 'pending' ? pendingItems : items;

  return (
    <div className="space-y-6">
      <Link to="/learnings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to My Learnings
      </Link>

      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">Mentor Topic Approvals</h1>
        <p className="mt-1 text-sm text-app-muted">
          Review topic completion requests submitted by learners enrolled in your courses.
        </p>
      </div>

      <div className="flex gap-2 border-b border-app-border">
        <button
          type="button"
          onClick={() => setTab('pending')}
          className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            tab === 'pending'
              ? 'border-primary text-primary'
              : 'border-transparent text-app-muted hover:text-app-fg'
          }`}
        >
          Pending ({pendingItems.length})
        </button>
        <button
          type="button"
          onClick={() => setTab('all')}
          className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            tab === 'all'
              ? 'border-primary text-primary'
              : 'border-transparent text-app-muted hover:text-app-fg'
          }`}
        >
          All Reviewed ({items.length})
        </button>
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading approval requests..." />
      ) : displayed.length === 0 ? (
        <EmptyState
          icon={ClipboardCheck}
          title={tab === 'pending' ? 'No pending requests' : 'No review history yet'}
          description="Learner submissions for your courses will appear here."
        />
      ) : (
        <div className="space-y-3">
          {displayed.map((item) => (
            <div key={item.progress_id} className="card p-5">
              <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                <div className="flex items-start gap-3">
                  <Avatar src={item.learner_image} name={item.learner_name} size="md" />
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-bold text-app-fg">{item.learner_name}</span>
                      <StatusBadge status={item.status} />
                    </div>
                    <p className="text-sm font-semibold text-primary">
                      {item.course_name} — Topic {item.topic_order}: {item.topic_title}
                    </p>
                    {item.submission_note && (
                      <p className="rounded-xl bg-app-surface-variant/60 px-3 py-2 text-xs text-app-fg">
                        {item.submission_note}
                      </p>
                    )}
                    {item.rejection_reason && (
                      <p className="rounded-xl bg-app-error-container px-3 py-2 text-xs text-app-error-container-fg">
                        Revision reason: {item.rejection_reason}
                      </p>
                    )}
                    <p className="text-[11px] text-app-muted">
                      Submitted {formatTimestamp(item.submitted_at)}
                    </p>
                  </div>
                </div>

                {item.status === 'awaiting_approval' && (
                  <div className="flex shrink-0 gap-2">
                    <button
                      type="button"
                      disabled={busyId === item.progress_id}
                      onClick={() => handleApprove(item)}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-emerald-700 disabled:opacity-60"
                    >
                      <Check className="h-3.5 w-3.5" />
                      Approve
                    </button>
                    <button
                      type="button"
                      disabled={busyId === item.progress_id}
                      onClick={() => {
                        setRejectTarget(item);
                        setReason('');
                      }}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-red-300 bg-transparent px-3.5 py-2 text-xs font-semibold text-red-600 transition hover:bg-red-50 dark:border-red-800 dark:text-red-400 dark:hover:bg-red-950/40"
                    >
                      <X className="h-3.5 w-3.5" />
                      Reject
                    </button>
                  </div>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <Modal
        open={Boolean(rejectTarget)}
        onClose={() => !busyId && setRejectTarget(null)}
        title="Request Revision"
      >
        <form onSubmit={handleReject} className="space-y-4">
          <p className="text-sm text-app-muted">
            Provide clear feedback for <strong className="text-app-fg">{rejectTarget?.learner_name}</strong> on{' '}
            <strong className="text-app-fg">{rejectTarget?.topic_title}</strong>.
          </p>
          <textarea
            rows={4}
            maxLength={500}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Explain what should be improved before resubmitting..."
            className="input-field resize-none"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setRejectTarget(null)}
              disabled={Boolean(busyId)}
              className="btn-secondary"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={Boolean(busyId)}
              className="inline-flex items-center justify-center rounded-xl bg-red-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-red-700 disabled:opacity-60"
            >
              {busyId ? 'Sending...' : 'Request Revision'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
