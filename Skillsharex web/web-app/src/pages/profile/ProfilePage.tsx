import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, BookOpen, Edit3, Mail, Phone, Settings, Star } from 'lucide-react';
import { getProfile } from '../../api/profile';
import { getUserOwnedCourses } from '../../api/courses';
import { getLearnerSkills } from '../../api/learnings';
import { getUserReviews } from '../../api/reviews';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import type { LearnerSkillProgress, OwnedCourse, ProfileData, ReviewItem } from '../../types';
import { Avatar } from '../../components/Avatar';
import { RatingStars } from '../../components/RatingStars';
import { ProgressBar, StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

export const ProfilePage: React.FC = () => {
  const { user, imageVersion, updateUserLocal } = useAuth();
  const userId = user?.id || 0;

  const [profile, setProfile] = useState<ProfileData | null>(null);
  const [courses, setCourses] = useState<OwnedCourse[]>([]);
  const [skills, setSkills] = useState<LearnerSkillProgress[]>([]);
  const [received, setReceived] = useState<ReviewItem[]>([]);
  const [given, setGiven] = useState<ReviewItem[]>([]);
  const [tab, setTab] = useState<'overview' | 'received' | 'given'>('overview');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadAll = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const [profRes, myCourses, learnerSkills, revs] = await Promise.all([
        getProfile(userId),
        getUserOwnedCourses(userId),
        getLearnerSkills(userId),
        getUserReviews(userId),
      ]);
      if (profRes.ok && profRes.data) {
        setProfile(profRes.data);
        updateUserLocal({
          full_name: profRes.data.name,
          role: profRes.data.role,
          profile_image: profRes.data.profile_image,
        });
      }
      setCourses(myCourses);
      setSkills(learnerSkills);
      setReceived(revs.received);
      setGiven(revs.given);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId, updateUserLocal]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  if (isLoading) return <Spinner fullScreen label="Loading profile..." />;

  if (errorMsg || !profile) {
    return (
      <EmptyState
        icon={Award}
        title="Unable to load profile"
        description={errorMsg || 'Please try again.'}
        action={
          <button type="button" onClick={loadAll} className="btn-primary">
            Retry
          </button>
        }
      />
    );
  }

  return (
    <div className="space-y-6">
      {/* Profile Hero */}
      <div className="card overflow-hidden">
        <div className="h-24 bg-header-gradient" />
        <div className="px-6 pb-6">
          <div className="-mt-12 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
            <div className="flex items-end gap-4">
              <Avatar
                src={profile.profile_image}
                name={profile.name}
                size="xl"
                version={imageVersion}
                className="rounded-full bg-app-surface p-1"
              />
              <div className="pb-1">
                <h1 className="text-2xl font-extrabold text-app-fg">{profile.name}</h1>
                <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-app-muted">
                  <span className="rounded-full bg-primary-container px-2.5 py-0.5 font-semibold capitalize text-primary-container-fg">
                    {profile.role}
                  </span>
                  <RatingStars rating={profile.rating} count={profile.rating_count} />
                </div>
              </div>
            </div>

            <div className="flex flex-wrap gap-2">
              <Link to="/profile/edit" className="btn-primary py-2 text-xs">
                <Edit3 className="h-3.5 w-3.5" /> Edit Profile
              </Link>
              <Link to="/settings" className="btn-secondary py-2 text-xs">
                <Settings className="h-3.5 w-3.5" /> Settings
              </Link>
            </div>
          </div>

          <div className="mt-5 flex flex-wrap gap-4 text-sm text-app-muted">
            <span className="inline-flex items-center gap-1.5">
              <Mail className="h-4 w-4" /> {profile.email}
            </span>
            {profile.phone && (
              <span className="inline-flex items-center gap-1.5">
                <Phone className="h-4 w-4" /> {profile.phone}
              </span>
            )}
          </div>

          {/* Stats */}
          <div className="mt-5 grid grid-cols-3 gap-3 sm:max-w-md">
            <div className="rounded-2xl bg-app-surface-variant/60 p-3 text-center">
              <p className="text-xl font-extrabold text-app-fg">{profile.rating.toFixed(1)}</p>
              <p className="text-[11px] font-medium text-app-muted">Rating</p>
            </div>
            <div className="rounded-2xl bg-app-surface-variant/60 p-3 text-center">
              <p className="text-xl font-extrabold text-app-fg">{profile.rating_count}</p>
              <p className="text-[11px] font-medium text-app-muted">Reviews</p>
            </div>
            <div className="rounded-2xl bg-app-surface-variant/60 p-3 text-center">
              <p className="text-xl font-extrabold text-app-fg">{courses.length}</p>
              <p className="text-[11px] font-medium text-app-muted">Courses</p>
            </div>
          </div>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex gap-2 overflow-x-auto border-b border-app-border">
        {[
          { key: 'overview', label: 'Overview' },
          { key: 'received', label: `Reviews Received (${received.length})` },
          { key: 'given', label: `Reviews Given (${given.length})` },
        ].map(({ key, label }) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key as 'overview' | 'received' | 'given')}
            className={`shrink-0 border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              tab === key
                ? 'border-primary text-primary'
                : 'border-transparent text-app-muted hover:text-app-fg'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div className="grid gap-6 lg:grid-cols-2">
          <div className="card space-y-4 p-5">
            <div>
              <h2 className="text-sm font-bold text-app-fg">Declared Skills</h2>
              {profile.skills.length === 0 ? (
                <p className="mt-2 text-xs text-app-muted">No skills added yet.</p>
              ) : (
                <div className="mt-2 flex flex-wrap gap-2">
                  {profile.skills.map((sk) => (
                    <span
                      key={sk}
                      className="rounded-xl bg-primary-container px-3 py-1 text-xs font-semibold text-primary-container-fg"
                    >
                      {sk}
                    </span>
                  ))}
                </div>
              )}
            </div>

            <div className="border-t border-app-border pt-4">
              <h2 className="text-sm font-bold text-app-fg">Interests</h2>
              {profile.interests.length === 0 ? (
                <p className="mt-2 text-xs text-app-muted">Add interests in Edit Profile to improve mentor recommendations.</p>
              ) : (
                <div className="mt-2 flex flex-wrap gap-2">
                  {profile.interests.map((item) => (
                    <span
                      key={item}
                      className="rounded-xl bg-app-surface-variant px-3 py-1 text-xs font-medium text-app-fg"
                    >
                      {item}
                    </span>
                  ))}
                </div>
              )}
            </div>
          </div>

          <div className="card space-y-3 p-5">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold text-app-fg">Verified Skill Progress</h2>
              <Link to="/learnings" className="text-xs font-semibold text-primary hover:underline">
                View Learnings
              </Link>
            </div>
            {skills.length === 0 ? (
              <p className="text-xs text-app-muted">Complete mentor-approved topics to unlock verified skill progress.</p>
            ) : (
              skills.map((sk) => (
                <div key={sk.skill_name} className="space-y-1">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-semibold text-app-fg">{sk.skill_name}</span>
                    <span className="font-bold text-primary">{Math.round(sk.progress_percentage)}%</span>
                  </div>
                  <ProgressBar value={sk.progress_percentage} />
                </div>
              ))
            )}
          </div>

          <div className="card p-5 lg:col-span-2">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-sm font-bold text-app-fg">My Courses ({courses.length})</h2>
              <Link to="/my-courses" className="text-xs font-semibold text-primary hover:underline">
                Manage Courses
              </Link>
            </div>
            {courses.length === 0 ? (
              <p className="text-xs text-app-muted">You haven&apos;t created any courses yet.</p>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {courses.map((c) => {
                  const imgUrl = resolveMediaUrl(c.image_path);
                  return (
                    <Link
                      key={c.id}
                      to={`/courses/${c.id}`}
                      className="flex items-center gap-3 rounded-xl border border-app-border p-3 transition hover:border-primary/40"
                    >
                      <div className="h-12 w-12 shrink-0 overflow-hidden rounded-lg bg-app-surface-variant">
                        {imgUrl ? (
                          <img src={imgUrl} alt={c.title} className="h-full w-full object-cover" />
                        ) : (
                          <div className="flex h-full items-center justify-center text-app-muted">
                            <BookOpen className="h-5 w-5" />
                          </div>
                        )}
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-bold text-app-fg">{c.title}</p>
                        <StatusBadge status={c.status} className="mt-1" />
                      </div>
                    </Link>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'received' && <ReviewList items={received} mode="received" />}
      {tab === 'given' && <ReviewList items={given} mode="given" />}
    </div>
  );
};

const ReviewList: React.FC<{ items: ReviewItem[]; mode: 'received' | 'given' }> = ({
  items,
  mode,
}) => {
  if (items.length === 0) {
    return (
      <EmptyState
        icon={Star}
        title={mode === 'received' ? 'No reviews received yet' : 'No reviews given yet'}
        description={
          mode === 'received'
            ? 'Feedback from learners will appear here.'
            : 'Reviews you leave for mentors and courses will appear here.'
        }
      />
    );
  }
  return (
    <div className="space-y-3">
      {items.map((rev) => (
        <div key={rev.id} className="card p-4">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-sm font-bold text-app-fg">
                {mode === 'received' ? rev.reviewer_name : `To: ${rev.mentor_name}`}
              </p>
              <p className="text-xs text-app-muted">{formatTimestamp(rev.created_at)}</p>
            </div>
            <RatingStars rating={rev.rating} />
          </div>
          {rev.course_title && (
            <p className="mt-1.5 text-xs font-medium text-primary">Course: {rev.course_title}</p>
          )}
          <p className="mt-2 text-sm text-app-fg">{rev.comment}</p>
        </div>
      ))}
    </div>
  );
};
