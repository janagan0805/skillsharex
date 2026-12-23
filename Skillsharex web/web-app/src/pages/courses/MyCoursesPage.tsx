import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { BookOpen, Edit3, ImagePlus, MoreVertical, Plus, Trash2 } from 'lucide-react';
import { createCourse, deleteMyCourse, getUserOwnedCourses, updateCourse } from '../../api/courses';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { OwnedCourse } from '../../types';
import { Modal } from '../../components/Modal';
import { RatingStars } from '../../components/RatingStars';
import { StatusBadge } from '../../components/StatusBadge';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { resolveMediaUrl } from '../../utils/format';

const CATEGORY_OPTIONS = ['UI/UX', 'Android', 'Java', 'Design', 'React', 'Node', 'Python', 'Web Development', 'Data Science', 'Marketing'];

export const MyCoursesPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const userId = user?.id || 0;

  const [courses, setCourses] = useState<OwnedCourse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [openMenuId, setOpenMenuId] = useState<number | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<OwnedCourse | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<OwnedCourse | null>(null);

  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('Android');
  const [description, setDescription] = useState('');
  const [status, setStatus] = useState<'active' | 'inactive'>('inactive');
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [imagePreview, setImagePreview] = useState<string | null>(null);
  const [formError, setFormError] = useState('');
  const [isSaving, setIsSaving] = useState(false);

  const loadCourses = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await getUserOwnedCourses(userId);
      setCourses(list);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadCourses();
  }, [loadCourses]);

  useEffect(() => {
    if (openMenuId === null) return;
    const close = () => setOpenMenuId(null);
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpenMenuId(null);
    };
    window.addEventListener('click', close);
    window.addEventListener('keydown', onKey);
    return () => {
      window.removeEventListener('click', close);
      window.removeEventListener('keydown', onKey);
    };
  }, [openMenuId]);

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setIsDeleting(true);
    try {
      const res = await deleteMyCourse(userId, deleteTarget.id, 'created');
      if (res.ok) {
        setCourses((prev) => prev.filter((c) => c.id !== deleteTarget.id));
        showToast(
          'Course moved to Recently Deleted.',
          'success',
          {
            label: 'View',
            onClick: () => navigate('/recently-deleted'),
          },
          6000
        );
      } else {
        showToast(res.message || 'Failed to delete course.', 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsDeleting(false);
      setDeleteTarget(null);
    }
  };

  const openCreate = () => {
    setEditing(null);
    setTitle('');
    setCategory('Android');
    setDescription('');
    setStatus(courses.some((c) => c.status === 'active') ? 'inactive' : 'active');
    setImageFile(null);
    setImagePreview(null);
    setFormError('');
    setModalOpen(true);
  };

  const openEdit = (course: OwnedCourse) => {
    setEditing(course);
    setTitle(course.title);
    setCategory(course.category || 'Android');
    setDescription(course.description || '');
    setStatus(course.status === 'active' ? 'active' : 'inactive');
    setImageFile(null);
    setImagePreview(resolveMediaUrl(course.image_path));
    setFormError('');
    setModalOpen(true);
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setImageFile(file);
    setImagePreview(URL.createObjectURL(file));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError('');

    if (!title.trim()) {
      setFormError('Course title is required.');
      return;
    }
    if (!editing && !imageFile) {
      setFormError('A course cover image is required.');
      return;
    }

    setIsSaving(true);
    try {
      if (editing) {
        const res = await updateCourse({
          courseId: editing.id,
          userId,
          title: title.trim(),
          category: category.trim(),
          description: description.trim(),
          status,
        });
        if (res.ok) {
          showToast('Course updated successfully.', 'success');
          setModalOpen(false);
          await loadCourses();
        } else {
          setFormError(res.message);
        }
      } else if (imageFile) {
        const res = await createCourse({
          userId,
          title: title.trim(),
          category: category.trim(),
          description: description.trim(),
          status,
          image: imageFile,
        });
        if (res.ok) {
          showToast('Course created successfully!', 'success');
          setModalOpen(false);
          await loadCourses();
        } else {
          setFormError(res.message);
        }
      }
    } catch (err) {
      setFormError(extractErrorMessage(err));
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-extrabold text-app-fg">My Courses</h1>
          <p className="mt-1 text-sm text-app-muted">
            Create and manage courses you teach. Only one course can be active at a time.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link to="/recently-deleted" className="btn-secondary">
            <Trash2 className="h-4 w-4" />
            Recently Deleted
          </Link>
          <button type="button" onClick={openCreate} className="btn-gradient">
            <Plus className="h-4 w-4" />
            Create Course
          </button>
        </div>
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading your courses..." />
      ) : courses.length === 0 ? (
        <EmptyState
          icon={BookOpen}
          title="No courses created yet"
          description="Share your expertise by publishing a free course for peers."
          action={
            <button type="button" onClick={openCreate} className="btn-primary">
              Create Your First Course
            </button>
          }
        />
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {courses.map((course) => {
            const imgUrl = resolveMediaUrl(course.image_path);
            return (
              <div key={course.id} className="card flex flex-col">
                <Link to={`/courses/${course.id}`} className="relative h-40 overflow-hidden rounded-t-2xl bg-app-surface-variant">
                  {imgUrl ? (
                    <img src={imgUrl} alt={course.title} className="h-full w-full object-cover" />
                  ) : (
                    <div className="flex h-full items-center justify-center text-app-muted">
                      <BookOpen className="h-10 w-10" />
                    </div>
                  )}
                  <div className="absolute right-3 top-3">
                    <StatusBadge status={course.status} />
                  </div>
                </Link>
                <div className="flex flex-1 flex-col p-4">
                  <div className="flex items-start justify-between gap-2">
                    <Link to={`/courses/${course.id}`} className="truncate text-base font-bold text-app-fg hover:text-primary">
                      {course.title}
                    </Link>
                    <div className="relative shrink-0" onClick={(e) => e.stopPropagation()}>
                      <button
                        type="button"
                        onClick={() => setOpenMenuId(openMenuId === course.id ? null : course.id)}
                        className="rounded-lg p-1 text-app-muted hover:bg-app-surface-variant hover:text-app-fg"
                        aria-label="Course options"
                      >
                        <MoreVertical className="h-4 w-4" />
                      </button>
                      {openMenuId === course.id && (
                        <div className="absolute right-0 top-8 z-20 w-44 overflow-hidden rounded-xl border border-app-border bg-app-surface shadow-lg">
                          <button
                            type="button"
                            onClick={() => {
                              setOpenMenuId(null);
                              openEdit(course);
                            }}
                            className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-xs font-medium text-app-fg hover:bg-app-surface-variant"
                          >
                            <Edit3 className="h-3.5 w-3.5" /> Edit Course
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setOpenMenuId(null);
                              setDeleteTarget(course);
                            }}
                            className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-xs font-medium text-red-600 hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/40"
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Delete
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                  <div className="mt-1 flex items-center justify-between gap-2">
                    {course.category ? (
                      <p className="text-xs font-medium text-primary">{course.category}</p>
                    ) : (
                      <span />
                    )}
                    <RatingStars rating={course.rating} count={course.rating_count} />
                  </div>
                  <p className="mt-2 line-clamp-2 flex-1 text-xs text-app-muted">
                    {course.description || 'No description provided.'}
                  </p>
                  <div className="mt-4 flex gap-2">
                    <button
                      type="button"
                      onClick={() => openEdit(course)}
                      className="btn-secondary flex-1 py-2 text-xs"
                    >
                      <Edit3 className="h-3.5 w-3.5" />
                      Edit Course
                    </button>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(course)}
                      aria-label={`Delete ${course.title}`}
                      title="Move to Recently Deleted"
                      className="inline-flex items-center justify-center rounded-xl border border-red-200 px-3 py-2 text-xs font-semibold text-red-600 transition hover:bg-red-50 dark:border-red-900 dark:text-red-400 dark:hover:bg-red-950/40"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <Modal
        open={modalOpen}
        onClose={() => !isSaving && setModalOpen(false)}
        title={editing ? 'Edit Course' : 'Create Course'}
        maxWidth="max-w-lg"
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          {!editing && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-app-muted">
                Cover Image (required: JPG, PNG, WebP)
              </label>
              <label className="flex cursor-pointer flex-col items-center justify-center overflow-hidden rounded-xl border-2 border-dashed border-app-border bg-app-surface-variant/40 p-4 text-center transition hover:border-primary">
                {imagePreview ? (
                  <img src={imagePreview} alt="Preview" className="h-36 w-full rounded-lg object-cover" />
                ) : (
                  <div className="flex flex-col items-center gap-2 py-4 text-app-muted">
                    <ImagePlus className="h-8 w-8" />
                    <span className="text-xs font-medium">Click to upload cover image</span>
                  </div>
                )}
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handleFileChange}
                  className="hidden"
                />
              </label>
            </div>
          )}

          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Title</label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g., Modern Android with Jetpack Compose"
              className="input-field"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Category</label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="input-field"
            >
              {CATEGORY_OPTIONS.map((opt) => (
                <option key={opt} value={opt}>
                  {opt}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Description</label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Describe what learners will gain..."
              className="input-field resize-none"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Status</label>
            <div className="flex gap-3">
              {(['active', 'inactive'] as const).map((val) => (
                <button
                  key={val}
                  type="button"
                  onClick={() => setStatus(val)}
                  className={`flex-1 rounded-xl border px-3 py-2 text-sm font-semibold capitalize transition ${
                    status === val
                      ? 'border-primary bg-primary-container text-primary'
                      : 'border-app-border bg-app-surface text-app-muted'
                  }`}
                >
                  {val}
                </button>
              ))}
            </div>
            <p className="mt-1 text-[11px] text-app-muted">
              Only one course can be active at a time. Activating another requires deactivating the current one.
            </p>
          </div>

          {formError && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {formError}
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} disabled={isSaving} className="btn-secondary">
              Cancel
            </button>
            <button type="submit" disabled={isSaving} className="btn-primary">
              {isSaving ? 'Saving...' : editing ? 'Save Changes' : 'Create Course'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(deleteTarget)}
        onClose={() => !isDeleting && setDeleteTarget(null)}
        title="Move course to Recently Deleted?"
      >
        <p className="text-sm text-app-muted">
          <strong className="text-app-fg">{deleteTarget?.title}</strong> will be removed from your My Courses and moved to Recently Deleted. You can restore it anytime. Other users and the shared course record are never affected.
        </p>
        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            disabled={isDeleting}
            onClick={() => setDeleteTarget(null)}
            className="btn-secondary"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={isDeleting}
            onClick={handleConfirmDelete}
            className="rounded-xl bg-red-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-red-700 disabled:opacity-60"
          >
            {isDeleting ? 'Moving...' : 'Move to Recently Deleted'}
          </button>
        </div>
      </Modal>
    </div>
  );
};
