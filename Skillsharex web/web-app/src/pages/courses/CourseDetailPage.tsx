import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Award,
  BookOpen,
  Briefcase,
  CheckCircle2,
  Clock,
  Globe,
  Layers,
  ListChecks,
  RefreshCw,
  Star,
  Target,
} from 'lucide-react';
import { checkEnrollment, enrollCourse, generateCourseAi, getCourseDetail } from '../../api/courses';
import { addReview, getMentorReviews } from '../../api/reviews';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { CourseDetail, ReviewItem } from '../../types';
import { Avatar } from '../../components/Avatar';
import { RatingInput, RatingStars } from '../../components/RatingStars';
import { StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

export const CourseDetailPage: React.FC = () => {
  const { courseId } = useParams<{ courseId: string }>();
  const id = Number(courseId || 0);
  const navigate = useNavigate();
  const { user } = useAuth();
  const { showToast } = useToast();

  const [course, setCourse] = useState<CourseDetail | null>(null);
  const [isEnrolled, setIsEnrolled] = useState(false);
  const [reviews, setReviews] = useState<ReviewItem[]>([]);
  const [activeTab, setActiveTab] = useState<'overview' | 'reviews'>('overview');

  const [isLoading, setIsLoading] = useState(true);
  const [isEnrolling, setIsEnrolling] = useState(false);
  const [isRefreshingOverview, setIsRefreshingOverview] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [isSubmittingReview, setIsSubmittingReview] = useState(false);

  const loadData = useCallback(async () => {
    if (!id) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const detailRes = await getCourseDetail(id, true);
      if (!detailRes.ok || !detailRes.data) {
        setErrorMsg(detailRes.message || 'Course not found.');
        setCourse(null);
        return;
      }
      setCourse(detailRes.data);

      const promises: Promise<unknown>[] = [
        getMentorReviews(detailRes.data.mentor.id).then((list) =>
          setReviews(list.filter((r) => !r.course_id || r.course_id === id))
        ),
      ];
      if (user?.id) {
        promises.push(checkEnrollment(user.id, id).then((r) => setIsEnrolled(r.enrolled)));
      }
      await Promise.all(promises);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [id, user?.id]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleEnroll = async () => {
    if (!user || !course) return;
    setIsEnrolling(true);
    try {
      const res = await enrollCourse(user.id, course.id);
      if (res.ok) {
        setIsEnrolled(true);
        showToast(res.message || 'Enrolled successfully!', 'success');
        const eid = res.data?.enrollment_id;
        if (eid) {
          navigate(`/learnings/${eid}`);
        }
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsEnrolling(false);
    }
  };

  const handleRefreshOverview = async () => {
    if (!course) return;
    setIsRefreshingOverview(true);
    try {
      const res = await generateCourseAi(course.id, true);
      if (res.ok && res.data) {
        setCourse({ ...course, ai_details: res.data });
        showToast('Course overview updated.', 'success');
      } else {
        showToast(res.message || 'Unable to update course overview right now.', 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsRefreshingOverview(false);
    }
  };

  const handleSubmitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user || !course) return;
    if (!comment.trim()) {
      showToast('Please write a review comment.', 'error');
      return;
    }
    setIsSubmittingReview(true);
    try {
      const res = await addReview({
        mentor_id: course.mentor.id,
        reviewer_id: user.id,
        course_id: course.id,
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
      setIsSubmittingReview(false);
    }
  };

  if (isLoading) return <Spinner fullScreen label="Loading course details..." />;

  if (errorMsg || !course) {
    return (
      <div className="space-y-4">
        <Link to="/" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary">
          <ArrowLeft className="h-4 w-4" /> Back to Home
        </Link>
        <EmptyState icon={BookOpen} title="Course unavailable" description={errorMsg || 'Not found.'} />
      </div>
    );
  }

  const coverUrl = resolveMediaUrl(course.cover_image);
  const isOwner = user?.id === course.mentor.id;
  const isActive = course.status === 'active';
  const overviewData = course.ai_details;
  const hasStructuredOverview = overviewData.ai_status === 'ready' && Boolean(overviewData.overview);

  const descriptionParagraphs = (overviewData.detailed_description || course.description || '')
    .split(/\n{2,}/)
    .map((p) => p.trim())
    .filter(Boolean);

  const learningObjectives = overviewData.learning_objectives || [];
  const practicalApplications = overviewData.practical_applications || [];

  return (
    <div className="space-y-6">
      <Link to="/" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Dashboard
      </Link>

      {/* Course Header */}
      <div className="card overflow-hidden">
        <div className="grid md:grid-cols-5">
          <div className="relative h-56 bg-app-surface-variant md:col-span-2 md:h-auto">
            {coverUrl ? (
              <img src={coverUrl} alt={course.course_name} className="h-full w-full object-cover" />
            ) : (
              <div className="flex h-full items-center justify-center text-app-muted">
                <BookOpen className="h-14 w-14" />
              </div>
            )}
          </div>

          <div className="flex flex-col justify-between p-6 md:col-span-3">
            <div>
              <div className="flex flex-wrap items-center gap-2">
                {course.category && (
                  <span className="rounded-full bg-primary-container px-3 py-0.5 text-xs font-semibold text-primary-container-fg">
                    {course.category}
                  </span>
                )}
                <StatusBadge status={course.status} />
                <span className="rounded-full bg-emerald-100 px-3 py-0.5 text-xs font-semibold text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300">
                  Free
                </span>
              </div>

              <h1 className="mt-3 text-2xl font-extrabold text-app-fg">{course.course_name}</h1>
              <p className="mt-2 text-sm leading-relaxed text-app-muted">{course.description}</p>

              <div className="mt-4 flex flex-wrap items-center gap-4 text-xs text-app-muted">
                <RatingStars rating={course.rating} count={course.rating_count} size="md" />
                {overviewData.level && (
                  <span className="inline-flex items-center gap-1">
                    <Layers className="h-3.5 w-3.5" /> {overviewData.level}
                  </span>
                )}
                {overviewData.duration && (
                  <span className="inline-flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5" /> {overviewData.duration}
                  </span>
                )}
                {overviewData.language && (
                  <span className="inline-flex items-center gap-1">
                    <Globe className="h-3.5 w-3.5" /> {overviewData.language}
                  </span>
                )}
              </div>
            </div>

            <div className="mt-6 flex flex-col gap-4 border-t border-app-border pt-5 sm:flex-row sm:items-center sm:justify-between">
              <Link to={`/mentors/${course.mentor.id}`} className="flex items-center gap-3 hover:opacity-85">
                <Avatar
                  src={course.mentor.image}
                  name={course.mentor.name}
                  size="md"
                  online={course.mentor.status === 'online'}
                />
                <div>
                  <p className="text-xs text-app-muted">Mentor</p>
                  <p className="text-sm font-bold text-app-fg">{course.mentor.name}</p>
                </div>
              </Link>

              {isOwner ? (
                <div className="flex items-center gap-2">
                  <span className="rounded-xl bg-app-surface-variant px-3 py-2 text-xs font-medium text-app-muted">
                    Your course
                  </span>
                  <Link to="/my-courses" className="btn-secondary">
                    Manage
                  </Link>
                </div>
              ) : isEnrolled ? (
                <Link to="/learnings" className="btn-primary">
                  <CheckCircle2 className="h-4 w-4" />
                  Go to My Learnings
                </Link>
              ) : (
                <button
                  type="button"
                  disabled={!isActive || isEnrolling}
                  onClick={handleEnroll}
                  className="btn-gradient px-6"
                >
                  {isEnrolling
                    ? 'Enrolling...'
                    : isActive
                    ? 'Enroll for Free'
                    : 'Currently Inactive'}
                </button>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-app-border">
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setActiveTab('overview')}
            className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              activeTab === 'overview'
                ? 'border-primary text-primary'
                : 'border-transparent text-app-muted hover:text-app-fg'
            }`}
          >
            Course Overview
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('reviews')}
            className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              activeTab === 'reviews'
                ? 'border-primary text-primary'
                : 'border-transparent text-app-muted hover:text-app-fg'
            }`}
          >
            Reviews ({reviews.length})
          </button>
        </div>

        {activeTab === 'overview' && isOwner && (
          <button
            type="button"
            onClick={handleRefreshOverview}
            disabled={isRefreshingOverview}
            className="mb-1.5 inline-flex items-center gap-1.5 rounded-xl border border-app-border bg-app-surface px-3 py-1.5 text-xs font-semibold text-app-fg transition hover:bg-app-surface-variant disabled:opacity-60"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isRefreshingOverview ? 'animate-spin' : ''}`} />
            {isRefreshingOverview
              ? 'Updating Overview...'
              : hasStructuredOverview
              ? 'Refresh Overview'
              : 'Prepare Overview'}
          </button>
        )}
      </div>

      {activeTab === 'overview' ? (
        isRefreshingOverview ? (
          <Spinner label="Preparing course overview..." />
        ) : hasStructuredOverview ? (
          <div className="grid gap-6 lg:grid-cols-3">
            {/* Main Editorial Column */}
            <div className="space-y-6 lg:col-span-2">
              {/* 1. Course Introduction */}
              <section className="card border-l-4 border-l-primary p-6">
                <h2 className="text-lg font-bold text-app-fg">Course Introduction</h2>
                <p className="mt-2.5 text-[15px] leading-relaxed text-app-fg">
                  {overviewData.overview}
                </p>
              </section>

              {/* 2. Course Description */}
              {descriptionParagraphs.length > 0 && (
                <section className="card p-6">
                  <h2 className="text-lg font-bold text-app-fg">Course Description</h2>
                  <div className="mt-3 space-y-3 text-sm leading-relaxed text-app-muted">
                    {descriptionParagraphs.map((paragraph, idx) => (
                      <p key={idx}>{paragraph}</p>
                    ))}
                  </div>
                </section>
              )}

              {/* 3. What You Will Learn */}
              {overviewData.what_you_learn?.length > 0 && (
                <section className="card p-6">
                  <div className="flex items-center gap-2">
                    <ListChecks className="h-5 w-5 text-primary" />
                    <h2 className="text-lg font-bold text-app-fg">What You Will Learn</h2>
                  </div>
                  <ul className="mt-4 grid gap-3 sm:grid-cols-2">
                    {overviewData.what_you_learn.map((item) => (
                      <li key={item} className="flex items-start gap-2.5 text-sm leading-relaxed text-app-fg">
                        <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-500" />
                        <span>{item}</span>
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              {/* 4. Learning Objectives */}
              {learningObjectives.length > 0 && (
                <section className="card p-6">
                  <div className="flex items-center gap-2">
                    <Target className="h-5 w-5 text-primary" />
                    <h2 className="text-lg font-bold text-app-fg">Learning Objectives</h2>
                  </div>
                  <p className="mt-1.5 text-xs text-app-muted">
                    By working through this course, learners aim to accomplish the following objectives:
                  </p>
                  <ul className="mt-4 space-y-2.5">
                    {learningObjectives.map((objective, idx) => (
                      <li
                        key={objective}
                        className="flex items-start gap-3 rounded-xl border border-app-border bg-app-surface-variant/40 px-4 py-3 text-sm leading-relaxed text-app-fg"
                      >
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-primary-container text-[11px] font-bold text-primary">
                          {idx + 1}
                        </span>
                        <span>{objective}</span>
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              {/* 5. Topics Covered */}
              {overviewData.learning_topics?.length > 0 && (
                <section className="card p-6">
                  <div className="flex items-center gap-2">
                    <BookOpen className="h-5 w-5 text-primary" />
                    <h2 className="text-lg font-bold text-app-fg">Topics Covered</h2>
                  </div>
                  <ol className="mt-4 divide-y divide-app-border overflow-hidden rounded-xl border border-app-border">
                    {overviewData.learning_topics.map((topic, idx) => (
                      <li
                        key={topic}
                        className="flex items-center gap-3.5 bg-app-surface px-4 py-3.5 text-sm"
                      >
                        <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-primary-container text-xs font-bold text-primary">
                          {String(idx + 1).padStart(2, '0')}
                        </span>
                        <span className="font-semibold text-app-fg">{topic}</span>
                      </li>
                    ))}
                  </ol>
                </section>
              )}

              {/* 6. Practical Applications */}
              {practicalApplications.length > 0 && (
                <section className="card p-6">
                  <div className="flex items-center gap-2">
                    <Briefcase className="h-5 w-5 text-primary" />
                    <h2 className="text-lg font-bold text-app-fg">Practical Applications</h2>
                  </div>
                  <p className="mt-1.5 text-xs text-app-muted">
                    Real-world contexts where the concepts from this course can be applied:
                  </p>
                  <ul className="mt-4 space-y-2.5">
                    {practicalApplications.map((app) => (
                      <li
                        key={app}
                        className="flex items-start gap-2.5 text-sm leading-relaxed text-app-fg"
                      >
                        <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-primary" />
                        <span>{app}</span>
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              {/* 7. Expected Learning Outcomes */}
              {overviewData.expected_outcomes?.length > 0 && (
                <section className="card p-6">
                  <div className="flex items-center gap-2">
                    <Award className="h-5 w-5 text-primary" />
                    <h2 className="text-lg font-bold text-app-fg">Expected Learning Outcomes</h2>
                  </div>
                  <ul className="mt-4 space-y-2.5">
                    {overviewData.expected_outcomes.map((outcome) => (
                      <li
                        key={outcome}
                        className="flex items-start gap-2.5 text-sm leading-relaxed text-app-fg"
                      >
                        <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
                        <span>{outcome}</span>
                      </li>
                    ))}
                  </ul>
                </section>
              )}
            </div>

            {/* Side Rail */}
            <aside className="space-y-6">
              <div className="card space-y-4 p-5">
                <h2 className="text-base font-bold text-app-fg">Course Summary</h2>
                <dl className="divide-y divide-app-border text-sm">
                  {overviewData.level && (
                    <div className="flex items-center justify-between py-2.5">
                      <dt className="text-app-muted">Difficulty</dt>
                      <dd className="font-semibold text-app-fg">{overviewData.level}</dd>
                    </div>
                  )}
                  {overviewData.duration && (
                    <div className="flex items-center justify-between py-2.5">
                      <dt className="text-app-muted">Estimated Pace</dt>
                      <dd className="font-semibold text-app-fg">{overviewData.duration}</dd>
                    </div>
                  )}
                  {overviewData.language && (
                    <div className="flex items-center justify-between py-2.5">
                      <dt className="text-app-muted">Language</dt>
                      <dd className="font-semibold text-app-fg">{overviewData.language}</dd>
                    </div>
                  )}
                  <div className="flex items-center justify-between py-2.5">
                    <dt className="text-app-muted">Format</dt>
                    <dd className="font-semibold text-app-fg">Peer-to-Peer (Free)</dd>
                  </div>
                </dl>
              </div>

              {/* Skills You Will Develop */}
              {overviewData.skills_covered?.length > 0 && (
                <div className="card p-5">
                  <h2 className="text-base font-bold text-app-fg">Skills You Will Develop</h2>
                  <div className="mt-3 flex flex-wrap gap-2">
                    {overviewData.skills_covered.map((sk) => (
                      <span
                        key={sk}
                        className="rounded-xl bg-primary-container px-3 py-1.5 text-xs font-semibold text-primary-container-fg"
                      >
                        {sk}
                      </span>
                    ))}
                  </div>
                </div>
              )}

              {/* Prerequisites */}
              {overviewData.prerequisites?.length > 0 && (
                <div className="card p-5">
                  <h2 className="text-base font-bold text-app-fg">Prerequisites</h2>
                  <ul className="mt-3 space-y-2 text-sm text-app-muted">
                    {overviewData.prerequisites.map((prereq) => (
                      <li key={prereq} className="flex items-start gap-2">
                        <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-app-outline" />
                        <span>{prereq}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </aside>
          </div>
        ) : (
          <div className="space-y-4">
            {course.description && (
              <section className="card border-l-4 border-l-primary p-6">
                <h2 className="text-lg font-bold text-app-fg">Course Introduction</h2>
                <p className="mt-2 text-sm leading-relaxed text-app-muted">{course.description}</p>
              </section>
            )}
            <EmptyState
              icon={BookOpen}
              title="Detailed syllabus overview is being prepared"
              description="The structured course breakdown is not available yet. You can check back shortly or retry loading it below."
              action={
                <button
                  type="button"
                  onClick={handleRefreshOverview}
                  disabled={isRefreshingOverview}
                  className="btn-primary"
                >
                  <RefreshCw className={`h-4 w-4 ${isRefreshingOverview ? 'animate-spin' : ''}`} />
                  Load Course Overview
                </button>
              }
            />
          </div>
        )
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-3 lg:col-span-2">
            {reviews.length === 0 ? (
              <EmptyState icon={Star} title="No reviews yet" description="Share your feedback about this course." />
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
                  <p className="mt-2 text-sm text-app-fg">{rev.comment}</p>
                </div>
              ))
            )}
          </div>

          {!isOwner && (
            <div className="card h-fit p-5">
              <h3 className="text-base font-bold text-app-fg">Review This Course</h3>
              <form onSubmit={handleSubmitReview} className="mt-4 space-y-4">
                <div>
                  <p className="mb-1 text-xs font-semibold text-app-muted">Rating</p>
                  <RatingInput value={rating} onChange={setRating} />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-app-muted">Comment</label>
                  <textarea
                    rows={4}
                    value={comment}
                    onChange={(e) => setComment(e.target.value)}
                    placeholder="What did you learn?"
                    className="input-field resize-none"
                  />
                </div>
                <button type="submit" disabled={isSubmittingReview} className="btn-primary w-full">
                  {isSubmittingReview ? 'Submitting...' : 'Submit Review'}
                </button>
              </form>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
