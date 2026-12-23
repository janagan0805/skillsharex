import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Camera, Loader2, Plus, X } from 'lucide-react';
import { getProfile, updateProfile, uploadProfileImage } from '../../api/profile';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { Avatar } from '../../components/Avatar';
import { Spinner } from '../../components/Spinner';

export const EditProfilePage: React.FC = () => {
  const { user, imageVersion, updateUserLocal } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const userId = user?.id || 0;

  const [fullName, setFullName] = useState('');
  const [phone, setPhone] = useState('');
  const [role, setRole] = useState<'learner' | 'mentor'>('mentor');
  const [skills, setSkills] = useState<string[]>([]);
  const [interests, setInterests] = useState<string[]>([]);
  const [skillInput, setSkillInput] = useState('');
  const [interestInput, setInterestInput] = useState('');
  const [profileImage, setProfileImage] = useState<string | null>(null);

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);

  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  useEffect(() => {
    if (!userId) return;
    (async () => {
      try {
        const res = await getProfile(userId);
        if (res.ok && res.data) {
          setFullName(res.data.name || '');
          setPhone(res.data.phone || '');
          setRole(res.data.role === 'learner' ? 'learner' : 'mentor');
          setSkills(res.data.skills || []);
          setInterests(res.data.interests || []);
          setProfileImage(res.data.profile_image);
        }
      } catch (err) {
        setErrorMsg(extractErrorMessage(err));
      } finally {
        setIsLoading(false);
      }
    })();
  }, [userId]);

  const addTag = (
    value: string,
    list: string[],
    setList: (v: string[]) => void,
    clear: () => void
  ) => {
    const clean = value.trim();
    if (!clean) return;
    if (!list.some((item) => item.toLowerCase() === clean.toLowerCase())) {
      setList([...list, clean]);
    }
    clear();
  };

  const handleImagePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setSelectedFile(file);
    setPreviewUrl(URL.createObjectURL(file));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');

    if (!fullName.trim()) {
      setErrorMsg('Full name is required.');
      return;
    }
    if (phone.trim() && !/^[0-9]{10,15}$/.test(phone.trim())) {
      setErrorMsg('Phone number must be 10–15 digits.');
      return;
    }

    setIsSaving(true);
    try {
      let nextImage = profileImage;
      let bumped = false;

      if (selectedFile) {
        const uploadRes = await uploadProfileImage(userId, selectedFile);
        if (!uploadRes.ok || !uploadRes.data?.image_url) {
          setErrorMsg(uploadRes.message || 'Failed to upload profile photo.');
          setIsSaving(false);
          return;
        }
        nextImage = uploadRes.data.image_url;
        setProfileImage(nextImage);
        bumped = true;
      }

      const res = await updateProfile({
        user_id: userId,
        full_name: fullName.trim(),
        phone: phone.trim(),
        role,
        skills,
        interests,
      });

      if (res.ok) {
        updateUserLocal(
          { full_name: fullName.trim(), role, profile_image: nextImage },
          bumped
        );
        showToast('Profile updated successfully!', 'success');
        navigate('/profile');
      } else {
        setErrorMsg(res.message);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsSaving(false);
    }
  };

  if (isLoading) return <Spinner fullScreen label="Loading profile editor..." />;

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <Link to="/profile" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Profile
      </Link>

      <div className="card p-6 sm:p-8">
        <h1 className="text-2xl font-extrabold text-app-fg">Edit Profile</h1>
        <p className="mt-1 text-sm text-app-muted">
          Update your photo, skills, and interests to match with the right peers.
        </p>

        <form onSubmit={handleSubmit} className="mt-6 space-y-5">
          {/* Avatar Upload */}
          <div className="flex items-center gap-4">
            <div className="relative">
              {previewUrl ? (
                <img
                  src={previewUrl}
                  alt="Preview"
                  className="h-20 w-20 rounded-full object-cover ring-2 ring-primary"
                />
              ) : (
                <Avatar src={profileImage} name={fullName} size="xl" version={imageVersion} />
              )}
              <label
                className="absolute bottom-0 right-0 flex h-8 w-8 cursor-pointer items-center justify-center rounded-full bg-[#544DCA] text-white shadow transition hover:bg-[#4640b3]"
                title="Change photo"
              >
                <Camera className="h-4 w-4" />
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp,image/gif"
                  onChange={handleImagePick}
                  className="hidden"
                />
              </label>
            </div>
            <div>
              <p className="text-sm font-semibold text-app-fg">Profile Photo</p>
              <p className="text-xs text-app-muted">JPG, PNG, WebP, or GIF (max 10 MB)</p>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-app-muted">Full Name</label>
              <input
                type="text"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-app-muted">Phone Number</label>
              <input
                type="tel"
                value={phone}
                onChange={(e) => setPhone(e.target.value.replace(/\D/g, '').slice(0, 15))}
                className="input-field"
              />
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-app-muted">Primary Role</label>
            <div className="flex gap-3">
              {(['mentor', 'learner'] as const).map((r) => (
                <button
                  key={r}
                  type="button"
                  onClick={() => setRole(r)}
                  className={`flex-1 rounded-xl border px-3 py-2.5 text-sm font-semibold capitalize transition ${
                    role === r
                      ? 'border-primary bg-primary-container text-primary'
                      : 'border-app-border bg-app-surface text-app-muted'
                  }`}
                >
                  {r}
                </button>
              ))}
            </div>
          </div>

          {/* Skills */}
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Skills You Share</label>
            <div className="flex gap-2">
              <input
                type="text"
                value={skillInput}
                onChange={(e) => setSkillInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault();
                    addTag(skillInput, skills, setSkills, () => setSkillInput(''));
                  }
                }}
                placeholder="e.g., React, Android, UI/UX"
                className="input-field flex-1"
              />
              <button
                type="button"
                onClick={() => addTag(skillInput, skills, setSkills, () => setSkillInput(''))}
                className="btn-secondary px-3"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>
            <div className="mt-2 flex flex-wrap gap-2">
              {skills.map((sk) => (
                <span
                  key={sk}
                  className="inline-flex items-center gap-1 rounded-xl bg-primary-container px-3 py-1 text-xs font-semibold text-primary-container-fg"
                >
                  {sk}
                  <button
                    type="button"
                    onClick={() => setSkills(skills.filter((s) => s !== sk))}
                    aria-label={`Remove ${sk}`}
                  >
                    <X className="h-3 w-3" />
                  </button>
                </span>
              ))}
            </div>
          </div>

          {/* Interests */}
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Learning Interests</label>
            <div className="flex gap-2">
              <input
                type="text"
                value={interestInput}
                onChange={(e) => setInterestInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    e.preventDefault();
                    addTag(interestInput, interests, setInterests, () => setInterestInput(''));
                  }
                }}
                placeholder="e.g., Python, Data Science"
                className="input-field flex-1"
              />
              <button
                type="button"
                onClick={() => addTag(interestInput, interests, setInterests, () => setInterestInput(''))}
                className="btn-secondary px-3"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>
            <div className="mt-2 flex flex-wrap gap-2">
              {interests.map((item) => (
                <span
                  key={item}
                  className="inline-flex items-center gap-1 rounded-xl bg-app-surface-variant px-3 py-1 text-xs font-medium text-app-fg"
                >
                  {item}
                  <button
                    type="button"
                    onClick={() => setInterests(interests.filter((i) => i !== item))}
                    aria-label={`Remove ${item}`}
                  >
                    <X className="h-3 w-3" />
                  </button>
                </span>
              ))}
            </div>
          </div>

          {errorMsg && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {errorMsg}
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <Link to="/profile" className="btn-secondary">
              Cancel
            </Link>
            <button type="submit" disabled={isSaving} className="btn-primary">
              {isSaving ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Saving...
                </>
              ) : (
                'Save Changes'
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
