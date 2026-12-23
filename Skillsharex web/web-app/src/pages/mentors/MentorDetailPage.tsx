import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, BookOpen, MessageCircle, Phone, Star } from 'lucide-react';
import { getMentorDetail } from '../../api/mentors';
import { getUserOwnedCourses } from '../../api/courses';
import { addReview, getMentorReviews } from '../../api/reviews';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { MentorDetail, OwnedCourse, ReviewItem } from '../../types';
import { Avatar } from '../../components/Avatar';
import { RatingInput, RatingStars } from '../../components/RatingStars';
import { StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, getTelUrl, getWhatsAppUrl, resolveMediaUrl } from '../../utils/format';

export const MentorDetailPage: React.FC = () => {
  const { mentorId } = useParams<{ mentorId: string }>();
  const id = Number(mentorId || 0);
  const { user } = useAuth();
  const { showToast } = useToast();

  const [mentor, setMentor] = useState<MentorDetail | null>(null);
  const [courses, setCourses] = useState<OwnedCourse[]>([]);
  const [reviews, setReviews] = useState<ReviewItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    if (!id) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const [detail, mentorCourses, mentorReviews] = await Promise.all([
        getMentorDetail(id),
        getUserOwnedCourses(id),
        getMentorReviews(id),
      ]);
      if (!detail) {
        setErrorMsg('Mentor not found.');
      }
      setMentor(detail);
      setCourses(mentorCourses.filter((c) => c.status === 'active'));
      setReviews(mentorReviews);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleReviewSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !mentor) return;
    if (!comment.trim()) {
      showToast('Please write a review comment.', 'error');
      return;
    }

    setIsSubmitting(true);
    try {
      const res = await addReview({
        mentor_id: mentor.id,
        reviewer_id: user.id,
        rating,
        comment: comment.trim(),
      });
      if (res.ok) {
        showToast('Review submitted!', 'success');
        setComment('');
        setRating(5);
        await loadData();
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsSubmitting(false);
    }
  };

  if (isLoading) return <Spinner fullScreen label="Loading mentor profile..." />;

  if (errorMsg || !mentor) {
    return (
      <div className="space-y-4">
        <Link to="/mentors" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary">
          <ArrowLeft className="h-4 w-4" /> Back to Mentors
        </Link>
        <EmptyState icon={Star} title="Mentor unavailable" description={errorMsg || 'Not found.'} />
      </div>
    );
  }

  const telUrl = getTelUrl(mentor.phone);
  const waUrl = getWhatsAppUrl(mentor.phone);
  const isSelf = user?.id === mentor.id;

  return (
    <div className="space-y-6">
      <Link to="/mentors" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Mentors
      </Link>

      {/* Mentor Hero */}
      <div className="card overflow-hidden">
        <div className="h-24 bg-header-gradient" />
        <div className="px-6 pb-6">
          <div className="-mt-12 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
            <div className="flex items-end gap-4">
              <Avatar
                src={mentor.image}
                name={mentor.name}
                size="xl"
                online={mentor.status === 'online'}
                className="rounded-full bg-app-surface p-1"
              />
              <div className="pb-1">
                <h1 className="text-2xl font-extrabold text-app-fg">{mentor.name}</h1>
                <div className="mt-1 flex flex-wrap items-center gap-2">
                  <RatingStars rating={mentor.rating} count={mentor.ratingCount} size="md" />
                  <StatusBadge status={mentor.status} />
                </div>
              </div>
            </div>

            {!isSelf && (telUrl || waUrl) && (
              <div className="flex flex-wrap gap-2">
                {waUrl && (
                  <a
                    href={waUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-700"
                  >
                    <MessageCircle className="h-4 w-4" />
                    WhatsApp
                  </a>
                )}
                {telUrl && (
                  <a href={telUrl} className="btn-primary">
                    <Phone className="h-4 w-4" />
                    Call
                  </a>
                )}
              </div>
            )}
          </div>

          <p className="mt-5 text-sm leading-relaxed text-app-muted">{mentor.bio}</p>

          {mentor.expertiseList?.length > 0 && (
            <div className="mt-4 flex flex-wrap gap-2">
              {mentor.expertiseList.map((skill) => (
                <span
                  key={skill}
                  className="rounded-xl bg-primary-container px-3 py-1 text-xs font-semibold text-primary-container-fg"
                >
                  {skill}
                </span>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Mentor's Active Courses */}
      {courses.length > 0 && (
        <section className="space-y-3">
          <h2 className="text-lg font-bold text-app-fg">Courses by {mentor.name}</h2>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {courses.map((course) => {
              const imgUrl = resolveMediaUrl(course.image_path);
              return (
                <Link
                  key={course.id}
                  to={`/courses/${course.id}`}
                  className="card overflow-hidden transition hover:border-primary/40"
                >
                  <div className="h-32 bg-app-surface-variant">
                    {imgUrl ? (
                      <img src={imgUrl} alt={course.title} className="h-full w-full object-cover" />
                    ) : (
                      <div className="flex h-full items-center justify-center text-app-muted">
                        <BookOpen className="h-8 w-8" />
                      </div>
                    )}
                  </div>
                  <div className="p-4">
                    <h3 className="truncate text-sm font-bold text-app-fg">{course.title}</h3>
                    <p className="mt-1 line-clamp-2 text-xs text-app-muted">{course.description}</p>
                  </div>
                </Link>
              );
            })}
          </div>
        </section>
      )}

      {/* Reviews */}
      <section className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-3 lg:col-span-2">
          <h2 className="text-lg font-bold text-app-fg">Reviews ({reviews.length})</h2>
          {reviews.length === 0 ? (
            <EmptyState
              icon={Star}
              title="No reviews yet"
              description="Be the first learner to share feedback for this mentor."
            />
          ) : (
            reviews.map((rev) => (
              <div key={rev.id} className="card p-4">
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <Avatar src={rev.reviewer_image} name={rev.reviewer_name} size="sm" />
                    <div>
                      <p className="text-sm font-semibold text-app-fg">{rev.reviewer_name}</p>
                      <p className="text-xs text-app-muted">{formatTimestamp(rev.created_at)}</p>
                    </div>
                  </div>
                  <RatingStars rating={rev.rating} />
                </div>
                {rev.course_title && (
                  <p className="mt-2 text-xs font-medium text-primary">Course: {rev.course_title}</p>
                )}
                <p className="mt-2 text-sm text-app-fg">{rev.comment}</p>
              </div>
            ))
          )}
        </div>

        {/* Add Review */}
        {!isSelf && (
          <div className="card h-fit p-5">
            <h3 className="text-base font-bold text-app-fg">Write a Review</h3>
            <form onSubmit={handleReviewSubmit} className="mt-4 space-y-4">
              <div>
                <p className="mb-1 text-xs font-semibold text-app-muted">Your Rating</p>
                <RatingInput value={rating} onChange={setRating} />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-app-muted">Comment</label>
                <textarea
                  rows={4}
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                  placeholder="Share your learning experience..."
                  className="input-field resize-none"
                />
              </div>
              <button type="submit" disabled={isSubmitting} className="btn-primary w-full">
                {isSubmitting ? 'Submitting...' : 'Submit Review'}
              </button>
            </form>
          </div>
        )}
      </section>
    </div>
  );
};
