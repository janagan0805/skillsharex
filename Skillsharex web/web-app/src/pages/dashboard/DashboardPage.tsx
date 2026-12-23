import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, BookOpen, GraduationCap, Sparkles, Users, X } from 'lucide-react';
import { getAvailableCourses, getOnlineMentors, getRecommendedMentors } from '../../api/dashboard';
import { getTopMentors } from '../../api/mentors';
import { getMyLearnings } from '../../api/learnings';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import type { CourseSummary, EnrolledLearningCourse, MentorData, OnlineMentor } from '../../types';
import { Avatar } from '../../components/Avatar';
import { RatingStars } from '../../components/RatingStars';
import { ProgressBar, StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { resolveMediaUrl } from '../../utils/format';

const CATEGORIES = ['UI/UX', 'Android', 'Java', 'Design', 'React', 'Node', 'Python'];

export const DashboardPage: React.FC = () => {
  const { user } = useAuth();
  const userId = user?.id || 0;

  const [selectedCategory, setSelectedCategory] = useState<string | null>(null);
  const [onlineMentors, setOnlineMentors] = useState<OnlineMentor[]>([]);
  const [recommendedMentors, setRecommendedMentors] = useState<MentorData[]>([]);
  const [topMentors, setTopMentors] = useState<MentorData[]>([]);
  const [courses, setCourses] = useState<CourseSummary[]>([]);
  const [myLearnings, setMyLearnings] = useState<EnrolledLearningCourse[]>([]);
  const [pendingApprovals, setPendingApprovals] = useState(0);

  const [isLoading, setIsLoading] = useState(true);
  const [isFilteringCourses, setIsFilteringCourses] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadAll = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const [online, recommended, top, availCourses, learnings] = await Promise.all([
        getOnlineMentors(userId),
        getRecommendedMentors(userId),
        getTopMentors(userId),
        getAvailableCourses({ userId }),
        getMyLearnings(userId),
      ]);
      setOnlineMentors(online);
      setRecommendedMentors(recommended);
      setTopMentors(top);
      setCourses(availCourses);
      setMyLearnings(learnings.courses);
      setPendingApprovals(learnings.pending_approvals_count);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCategoryClick = async (category: string) => {
    const next = selectedCategory === category ? null : category;
    setSelectedCategory(next);
    setIsFilteringCourses(true);
    try {
      const list = await getAvailableCourses({ category: next || undefined, userId });
      setCourses(list);
    } catch {
      // keep existing list
    } finally {
      setIsFilteringCourses(false);
    }
  };

  const displayedCourses = selectedCategory
    ? courses
    : courses.filter((c) => c.status === 'active');

  if (isLoading) {
    return <Spinner fullScreen label="Loading your SkillShareX dashboard..." />;
  }

  return (
    <div className="space-y-8">
      {/* Header Banner */}
      <section className="overflow-hidden rounded-3xl bg-header-gradient p-6 text-white shadow-card sm:p-8">
        <div className="flex flex-col justify-between gap-6 md:flex-row md:items-center">
          <div>
            <p className="text-sm font-medium text-white/80">Welcome back,</p>
            <h1 className="mt-1 text-2xl font-extrabold tracking-tight sm:text-3xl">
              {user?.full_name || 'Learner'}
            </h1>
            <p className="mt-2 max-w-xl text-sm text-white/85">
              Discover peer mentors, explore free courses, and track your approved learning roadmap.
            </p>
            <div className="mt-5 flex flex-wrap gap-2.5">
              <Link
                to="/mentors"
                className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2 text-sm font-semibold text-[#544DCA] transition hover:bg-white/90"
              >
                <Users className="h-4 w-4" />
                Explore Mentors
              </Link>
              <Link
                to="/learnings"
                className="inline-flex items-center gap-2 rounded-xl bg-white/15 px-4 py-2 text-sm font-semibold text-white backdrop-blur transition hover:bg-white/25"
              >
                <GraduationCap className="h-4 w-4" />
                My Learnings
              </Link>
              <Link
                to="/assistant"
                className="inline-flex items-center gap-2 rounded-xl bg-[#0285FF] px-4 py-2 text-sm font-semibold text-white transition hover:brightness-110"
              >
                <Sparkles className="h-4 w-4" />
                Ask AI Assistant
              </Link>
            </div>
          </div>

          {/* Quick Stats */}
          <div className="grid grid-cols-3 gap-3 md:w-72">
            <div className="rounded-2xl bg-white/15 p-3 text-center backdrop-blur">
              <p className="text-2xl font-extrabold">{myLearnings.length}</p>
              <p className="text-[11px] font-medium text-white/80">Enrolled</p>
            </div>
            <div className="rounded-2xl bg-white/15 p-3 text-center backdrop-blur">
              <p className="text-2xl font-extrabold">{onlineMentors.length}</p>
              <p className="text-[11px] font-medium text-white/80">Online</p>
            </div>
            <Link
              to="/mentor-approvals"
              className="rounded-2xl bg-white/15 p-3 text-center backdrop-blur transition hover:bg-white/25"
            >
              <p className="text-2xl font-extrabold">{pendingApprovals}</p>
              <p className="text-[11px] font-medium text-white/80">Approvals</p>
            </Link>
          </div>
        </div>
      </section>

      {errorMsg && (
        <div className="flex items-center justify-between gap-4 rounded-2xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          <span>{errorMsg}</span>
          <button type="button" onClick={loadAll} className="font-semibold underline">
            Retry
          </button>
        </div>
      )}

      {/* Online Mentors Row */}
      {onlineMentors.length > 0 && (
        <section>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-lg font-bold text-app-fg">Mentors Online Now</h2>
            <Link to="/mentors" className="text-xs font-semibold text-primary hover:underline">
              See all
            </Link>
          </div>
          <div className="flex gap-4 overflow-x-auto pb-2">
            {onlineMentors.map((mentor) => (
              <Link
                key={mentor.id}
                to={`/mentors/${mentor.id}`}
                className="flex w-20 shrink-0 flex-col items-center gap-2 text-center transition hover:-translate-y-0.5"
              >
                <Avatar src={mentor.profile_image} name={mentor.full_name} size="lg" online />
                <span className="w-full truncate text-xs font-medium text-app-fg">
                  {mentor.full_name}
                </span>
              </Link>
            ))}
          </div>
        </section>
      )}

      {/* Category Filter Pills */}
      <section>
        <div className="flex gap-2 overflow-x-auto pb-1">
          {CATEGORIES.map((category) => {
            const active = selectedCategory === category;
            return (
              <button
                key={category}
                type="button"
                onClick={() => handleCategoryClick(category)}
                className={`inline-flex shrink-0 items-center gap-1.5 rounded-2xl border px-4 py-2 text-sm font-semibold transition ${
                  active
                    ? 'border-[#544DCA] bg-[#544DCA] text-white'
                    : 'border-app-border bg-app-surface text-app-fg hover:bg-app-surface-variant'
                }`}
              >
                <span>{category}</span>
                {active && <X className="h-3.5 w-3.5" />}
              </button>
            );
          })}
        </div>
      </section>

      {/* Continue Learning Snapshot */}
      <section>
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-app-fg">Continue Learning</h2>
          <Link to="/learnings" className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
            View all <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>

        {myLearnings.length === 0 ? (
          <EmptyState
            icon={GraduationCap}
            title="No enrolled courses yet"
            description="Browse available peer-led courses below to start tracking your roadmap."
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {myLearnings.slice(0, 3).map((item) => (
              <Link
                key={item.enrollment_id}
                to={`/learnings/${item.enrollment_id}`}
                className="card flex flex-col gap-3 p-4 transition hover:-translate-y-0.5 hover:border-primary/40"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <h3 className="truncate text-sm font-bold text-app-fg">{item.course_name}</h3>
                    <p className="mt-0.5 truncate text-xs text-app-muted">Mentor: {item.mentor_name}</p>
                  </div>
                  <StatusBadge status={item.learning_status} />
                </div>
                <div>
                  <div className="mb-1 flex items-center justify-between text-xs">
                    <span className="text-app-muted">
                      {item.completed_topics}/{item.total_topics} topics approved
                    </span>
                    <span className="font-bold text-primary">{Math.round(item.progress_percentage)}%</span>
                  </div>
                  <ProgressBar value={item.progress_percentage} />
                </div>
                {item.next_topic && (
                  <p className="truncate text-xs text-app-muted">
                    Next: <span className="font-medium text-app-fg">{item.next_topic}</span>
                  </p>
                )}
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* Available Courses */}
      <section>
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-app-fg">
            {selectedCategory ? `${selectedCategory} Courses` : 'Courses Available Now'}
          </h2>
          <Link to="/my-courses" className="text-xs font-semibold text-primary hover:underline">
            Manage my courses
          </Link>
        </div>

        {isFilteringCourses ? (
          <Spinner label="Filtering courses..." />
        ) : displayedCourses.length === 0 ? (
          <EmptyState
            icon={BookOpen}
            title="No courses found"
            description={
              selectedCategory
                ? `No courses matched "${selectedCategory}". Try clearing the filter.`
                : 'No active courses from other mentors are currently available.'
            }
          />
        ) : (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {displayedCourses.map((course) => {
              const imgUrl = resolveMediaUrl(course.cover_image);
              return (
                <Link
                  key={course.id}
                  to={`/courses/${course.id}`}
                  className="card group overflow-hidden transition hover:-translate-y-0.5 hover:border-primary/40"
                >
                  <div className="relative h-40 w-full overflow-hidden bg-app-surface-variant">
                    {imgUrl ? (
                      <img
                        src={imgUrl}
                        alt={course.course_name}
                        className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
                      />
                    ) : (
                      <div className="flex h-full items-center justify-center text-app-muted">
                        <BookOpen className="h-10 w-10" />
                      </div>
                    )}
                    {course.category && (
                      <span className="absolute left-3 top-3 rounded-full bg-black/60 px-2.5 py-0.5 text-[11px] font-semibold text-white backdrop-blur">
                        {course.category}
                      </span>
                    )}
                  </div>
                  <div className="p-4">
                    <div className="flex items-start justify-between gap-2">
                      <h3 className="line-clamp-1 text-base font-bold text-app-fg">
                        {course.course_name}
                      </h3>
                      <RatingStars rating={course.rating} count={course.rating_count} />
                    </div>
                    <p className="mt-1 flex items-center gap-1.5 text-xs text-app-muted">
                      <span
                        className={`h-2 w-2 rounded-full ${
                          course.mentor_online_status === 'online'
                            ? 'bg-brand-online'
                            : 'bg-app-outline'
                        }`}
                      />
                      <span>{course.mentor_name}</span>
                    </p>
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </section>

      {/* Recommended Mentors */}
      {recommendedMentors.length > 0 && (
        <section>
          <h2 className="mb-4 text-lg font-bold text-app-fg">Recommended Mentors</h2>
          <MentorCardGrid mentors={recommendedMentors} />
        </section>
      )}

      {/* Top Mentors */}
      {topMentors.length > 0 && (
        <section>
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-lg font-bold text-app-fg">Top Mentors For You</h2>
            <Link to="/mentors" className="inline-flex items-center gap-1 text-xs font-semibold text-primary hover:underline">
              Browse all <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>
          <MentorCardGrid mentors={topMentors} />
        </section>
      )}
    </div>
  );
};

const MentorCardGrid: React.FC<{ mentors: MentorData[] }> = ({ mentors }) => (
  <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
    {mentors.map((mentor) => (
      <Link
        key={mentor.id}
        to={`/mentors/${mentor.id}`}
        className="card flex items-center gap-4 p-4 transition hover:-translate-y-0.5 hover:border-primary/40"
      >
        <Avatar
          src={mentor.imageUrl}
          name={mentor.name}
          size="lg"
          online={mentor.status === 'online'}
        />
        <div className="min-w-0 flex-1">
          <h3 className="truncate text-sm font-bold text-app-fg">{mentor.name}</h3>
          <div className="mt-0.5">
            <RatingStars rating={mentor.rating} count={mentor.rating_count} />
          </div>
          {mentor.skill?.length > 0 && (
            <div className="mt-2 flex flex-wrap gap-1">
              {mentor.skill.slice(0, 3).map((sk) => (
                <span
                  key={sk}
                  className="rounded-lg bg-primary-container px-2 py-0.5 text-[11px] font-medium text-primary-container-fg"
                >
                  {sk}
                </span>
              ))}
            </div>
          )}
        </div>
      </Link>
    ))}
  </div>
);
