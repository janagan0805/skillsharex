import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Search, Users, X } from 'lucide-react';
import { getMentorsList } from '../../api/mentors';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import type { MentorData } from '../../types';
import { Avatar } from '../../components/Avatar';
import { RatingStars } from '../../components/RatingStars';
import { StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';

export const MentorsPage: React.FC = () => {
  const { user } = useAuth();
  const userId = user?.id || 0;

  const [allMentors, setAllMentors] = useState<MentorData[]>([]);
  const [search, setSearch] = useState('');
  const [selectedSkill, setSelectedSkill] = useState<string>('All');
  const [sortBy, setSortBy] = useState<'rating' | 'online' | 'reviews'>('rating');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadMentors = useCallback(async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await getMentorsList({
        userId,
        skill: selectedSkill !== 'All' ? selectedSkill : undefined,
        search: search.trim() || undefined,
        sort: sortBy,
      });
      setAllMentors(list.filter((m) => m.id !== userId));
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId, selectedSkill, search, sortBy]);

  useEffect(() => {
    const id = window.setTimeout(loadMentors, 200);
    return () => window.clearTimeout(id);
  }, [loadMentors]);

  // Build real skill chips from returned mentors
  const [knownSkills, setKnownSkills] = useState<string[]>([]);
  useEffect(() => {
    if (selectedSkill === 'All' && !search.trim() && allMentors.length > 0) {
      const set = new Set<string>();
      allMentors.forEach((m) => m.skill.forEach((s) => set.add(s)));
      setKnownSkills(Array.from(set).sort((a, b) => a.localeCompare(b)));
    }
  }, [allMentors, selectedSkill, search]);

  const hasFilters = Boolean(search.trim() || selectedSkill !== 'All' || sortBy !== 'rating');

  const skillOptions = useMemo(() => ['All', ...knownSkills], [knownSkills]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-extrabold text-app-fg">Discover Mentors</h1>
          <p className="mt-1 text-sm text-app-muted">
            Connect with peer mentors sharing real-world skills for free.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <label htmlFor="sort" className="text-xs font-semibold text-app-muted">
            Sort by:
          </label>
          <select
            id="sort"
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value as 'rating' | 'online' | 'reviews')}
            className="input-field w-auto py-2 text-xs font-semibold"
          >
            <option value="rating">Highest Rated</option>
            <option value="online">Online First</option>
            <option value="reviews">Most Reviewed</option>
          </select>
        </div>
      </div>

      {/* Search Bar */}
      <div className="relative">
        <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-app-muted" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search mentors by name or skill..."
          className="input-field pl-10 pr-10"
        />
        {search && (
          <button
            type="button"
            onClick={() => setSearch('')}
            className="absolute right-3 top-1/2 -translate-y-1/2 text-app-muted hover:text-app-fg"
            aria-label="Clear search"
          >
            <X className="h-4 w-4" />
          </button>
        )}
      </div>

      {/* Skill Filters */}
      {skillOptions.length > 1 && (
        <div className="flex gap-2 overflow-x-auto pb-1">
          {skillOptions.map((skill) => {
            const active = selectedSkill === skill;
            return (
              <button
                key={skill}
                type="button"
                onClick={() => setSelectedSkill(skill)}
                className={`shrink-0 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition ${
                  active
                    ? 'border-[#544DCA] bg-[#544DCA] text-white'
                    : 'border-app-border bg-app-surface text-app-fg hover:bg-app-surface-variant'
                }`}
              >
                {skill}
              </button>
            );
          })}
        </div>
      )}

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Finding mentors..." />
      ) : allMentors.length === 0 ? (
        <EmptyState
          icon={Users}
          title="No mentors found"
          description="Try adjusting your search or skill filter."
          action={
            hasFilters ? (
              <button
                type="button"
                onClick={() => {
                  setSearch('');
                  setSelectedSkill('All');
                  setSortBy('rating');
                }}
                className="btn-secondary"
              >
                Clear Filters
              </button>
            ) : undefined
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {allMentors.map((mentor) => (
            <div key={mentor.id} className="card flex flex-col justify-between p-5">
              <div>
                <div className="flex items-start gap-3.5">
                  <Avatar
                    src={mentor.imageUrl}
                    name={mentor.name}
                    size="lg"
                    online={mentor.status === 'online'}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center justify-between gap-2">
                      <h3 className="truncate text-base font-bold text-app-fg">{mentor.name}</h3>
                    </div>
                    <div className="mt-1 flex items-center gap-2">
                      <RatingStars rating={mentor.rating} count={mentor.rating_count} />
                      <StatusBadge status={mentor.status} />
                    </div>
                  </div>
                </div>

                {mentor.skill?.length > 0 && (
                  <div className="mt-4 flex flex-wrap gap-1.5">
                    {mentor.skill.map((sk) => (
                      <span
                        key={sk}
                        className="rounded-lg bg-primary-container px-2.5 py-1 text-xs font-medium text-primary-container-fg"
                      >
                        {sk}
                      </span>
                    ))}
                  </div>
                )}
              </div>

              <Link to={`/mentors/${mentor.id}`} className="btn-gradient mt-5 w-full">
                View Profile
              </Link>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
