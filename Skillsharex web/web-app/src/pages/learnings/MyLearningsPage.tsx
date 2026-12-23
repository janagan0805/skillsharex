import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, ChevronRight, ClipboardCheck, GraduationCap, History } from 'lucide-react';
import { getLearnerSkills, getLearningHistory, getMyLearnings } from '../../api/learnings';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import type { EnrolledLearningCourse, LearnerSkillProgress, LearningActivity } from '../../types';
import { Avatar } from '../../components/Avatar';
import { ProgressBar, StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

export const MyLearningsPage: React.FC = () => {
  const { user } = useAuth();
  const userId = user?.id || 0;

  const [tab, setTab] = useState<'courses' | 'skills' | 'history'>('courses');
  const [courses, setCourses] = useState<EnrolledLearningCourse[]>([]);
  const [skills, setSkills] = useState<LearnerSkillProgress[]>([]);
  const [history, setHistory] = useState<LearningActivity[]>([]);
  const [pendingApprovals, setPendingApprovals] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadLearnings = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const [learningsRes, skillsRes, historyRes] = await Promise.all([
        getMyLearnings(userId),
        getLearnerSkills(userId),
        getLearningHistory(userId, 50),
      ]);
      setCourses(learningsRes.courses);
      setPendingApprovals(learningsRes.pending_approvals_count);
      setSkills(skillsRes);
      setHistory(historyRes.length > 0 ? historyRes : learningsRes.recent_activities);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadLearnings();
  }, [loadLearnings]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-extrabold text-app-fg">My Learnings</h1>
          <p className="mt-1 text-sm text-app-muted">
            Track your enrolled courses, verified topic progress, and skill milestones.
          </p>
        </div>

        <Link to="/mentor-approvals" className="btn-primary">
          <ClipboardCheck className="h-4 w-4" />
          Mentor Approvals
          {pendingApprovals > 0 && (
            <span className="ml-1 rounded-full bg-white/25 px-2 py-0.5 text-xs font-bold">
              {pendingApprovals}
            </span>
          )}
        </Link>
      </div>

      {/* Tabs */}
      <div className="flex gap-2 overflow-x-auto border-b border-app-border">
        {[
          { key: 'courses', label: `Enrolled Courses (${courses.length})`, icon: GraduationCap },
          { key: 'skills', label: `Verified Skills (${skills.length})`, icon: Award },
          { key: 'history', label: 'Activity History', icon: History },
        ].map(({ key, label, icon: Icon }) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key as 'courses' | 'skills' | 'history')}
            className={`inline-flex shrink-0 items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              tab === key
                ? 'border-primary text-primary'
                : 'border-transparent text-app-muted hover:text-app-fg'
            }`}
          >
            <Icon className="h-4 w-4" />
            {label}
          </button>
        ))}
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading your learning progress..." />
      ) : tab === 'courses' ? (
        courses.length === 0 ? (
          <EmptyState
            icon={GraduationCap}
            title="You haven't enrolled in any courses yet"
            description="Explore available courses on the Home Dashboard to start learning."
            action={
              <Link to="/" className="btn-primary">
                Browse Courses
              </Link>
            }
          />
        ) : (
          <div className="grid gap-4 md:grid-cols-2">
            {courses.map((course) => {
              const imgUrl = resolveMediaUrl(course.cover_image);
              return (
                <Link
                  key={course.enrollment_id}
                  to={`/learnings/${course.enrollment_id}`}
                  className="card flex flex-col gap-4 p-4 transition hover:-translate-y-0.5 hover:border-primary/40"
                >
                  <div className="flex gap-4">
                    <div className="h-20 w-24 shrink-0 overflow-hidden rounded-xl bg-app-surface-variant">
                      {imgUrl ? (
                        <img
                          src={imgUrl}
                          alt={course.course_name}
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        <div className="flex h-full items-center justify-center text-app-muted">
                          <GraduationCap className="h-7 w-7" />
                        </div>
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex items-start justify-between gap-2">
                        <h3 className="line-clamp-1 text-base font-bold text-app-fg">
                          {course.course_name}
                        </h3>
                        <ChevronRight className="h-4 w-4 shrink-0 text-app-muted" />
                      </div>
                      <div className="mt-1 flex items-center gap-2">
                        <Avatar
                          src={course.mentor_image}
                          name={course.mentor_name}
                          size="xs"
                          online={course.mentor_online_status === 'online'}
                        />
                        <span className="truncate text-xs text-app-muted">{course.mentor_name}</span>
                      </div>
                      <div className="mt-2 flex flex-wrap items-center gap-2">
                        <StatusBadge status={course.learning_status} />
                        {course.awaiting_topics > 0 && (
                          <span className="text-[11px] font-medium text-amber-600 dark:text-amber-400">
                            {course.awaiting_topics} awaiting review
                          </span>
                        )}
                      </div>
                    </div>
                  </div>

                  <div>
                    <div className="mb-1.5 flex items-center justify-between text-xs">
                      <span className="text-app-muted">
                        {course.has_topics
                          ? `${course.completed_topics} of ${course.total_topics} topics approved`
                          : 'Syllabus topics not generated yet'}
                      </span>
                      <span className="font-bold text-primary">
                        {Math.round(course.progress_percentage)}%
                      </span>
                    </div>
                    <ProgressBar value={course.progress_percentage} />
                  </div>

                  {course.next_topic && (
                    <p className="rounded-xl bg-app-surface-variant/60 px-3 py-2 text-xs text-app-muted">
                      Next topic: <span className="font-semibold text-app-fg">{course.next_topic}</span>
                    </p>
                  )}
                </Link>
              );
            })}
          </div>
        )
      ) : tab === 'skills' ? (
        skills.length === 0 ? (
          <EmptyState
            icon={Award}
            title="No verified skill progress yet"
            description="Complete topics and get mentor approvals to build verified skill progress."
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {skills.map((skill) => (
              <div key={`${skill.skill_name}-${skill.skill_id}`} className="card space-y-3 p-5">
                <div className="flex items-start justify-between gap-2">
                  <h3 className="text-base font-bold text-app-fg">{skill.skill_name}</h3>
                  <StatusBadge status={skill.learning_status} />
                </div>
                <p className="text-xs text-app-muted">
                  Courses: <span className="text-app-fg">{skill.related_courses}</span>
                </p>
                <div>
                  <div className="mb-1 flex items-center justify-between text-xs">
                    <span className="text-app-muted">
                      {skill.completed_topics}/{skill.total_topics} approved topics
                    </span>
                    <span className="font-bold text-primary">
                      {Math.round(skill.progress_percentage)}%
                    </span>
                  </div>
                  <ProgressBar value={skill.progress_percentage} />
                </div>
              </div>
            ))}
          </div>
        )
      ) : history.length === 0 ? (
        <EmptyState
          icon={History}
          title="No learning activity yet"
          description="Your enrollments, topic starts, submissions, and approvals will appear here."
        />
      ) : (
        <div className="card divide-y divide-app-border">
          {history.map((act) => (
            <div key={act.id} className="flex flex-col gap-1 p-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p className="text-sm font-semibold text-app-fg">{act.activity_title}</p>
                {act.activity_description && (
                  <p className="mt-0.5 text-xs text-app-muted">{act.activity_description}</p>
                )}
                {act.course_name && (
                  <p className="mt-1 text-[11px] font-medium text-primary">{act.course_name}</p>
                )}
              </div>
              <span className="shrink-0 text-xs text-app-muted">
                {formatTimestamp(act.created_at)}
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
