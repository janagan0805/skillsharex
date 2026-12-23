export interface AuthUser {
  id: number;
  full_name: string;
  email: string;
  role: 'learner' | 'mentor' | string;
  profile_image: string | null;
}

export interface ProfileData {
  name: string;
  email: string;
  phone: string;
  interests: string[];
  role: 'learner' | 'mentor' | string;
  profile_image: string | null;
  rating: number;
  rating_count: number;
  notifications_enabled: boolean;
  skills: string[];
}

export interface OnlineMentor {
  id: number;
  full_name: string;
  profile_image: string | null;
}

export interface MentorData {
  id: number;
  name: string;
  status: 'online' | 'offline' | string;
  phone: string;
  imageUrl: string | null;
  rating: number;
  rating_count: number;
  skill: string[];
}

export interface MentorDetail {
  id: number;
  name: string;
  skill: string;
  phone: string;
  rating: number;
  ratingCount: number;
  bio: string;
  experienceYears: number;
  expertiseList: string[];
  image: string | null;
  status: string;
}

export interface CourseSummary {
  id: number;
  course_name: string;
  category: string;
  cover_image: string | null;
  rating: number;
  rating_count: number;
  mentor_name: string;
  mentor_online_status: string;
  status: 'active' | 'inactive' | string;
}

export interface OwnedCourse {
  id: number;
  title: string;
  category: string;
  description: string;
  image_path: string;
  rating: number;
  rating_count: number;
  status: 'active' | 'inactive' | string;
}

export interface CourseAiDetails {
  overview: string;
  detailed_description: string;
  what_you_learn: string[];
  learning_objectives?: string[];
  skills_covered: string[];
  level: string;
  duration: string;
  language: string;
  prerequisites: string[];
  learning_topics: string[];
  practical_applications?: string[];
  expected_outcomes: string[];
  ai_status: 'pending' | 'generating' | 'ready' | 'failed' | string;
  ai_generated_at?: string | null;
  ai_error?: string;
}

export interface CourseDetail {
  id: number;
  course_name: string;
  category: string;
  description: string;
  cover_image: string | null;
  rating: number;
  rating_count: number;
  status: 'active' | 'inactive' | string;
  ai_details: CourseAiDetails;
  mentor: {
    id: number;
    name: string;
    status: string;
    image: string | null;
    skill: string;
  };
}

export interface EnrolledCourseItem {
  enrollment_id: number;
  enrollment_status: string;
  enrolled_at: string;
  id: number;
  course_name: string;
  category: string;
  description: string;
  cover_image: string | null;
  rating: number;
  rating_count: number;
  status: string;
  mentor_id: number;
  mentor_name: string;
  mentor_online_status: string;
}

export type TopicStatus =
  | 'locked'
  | 'not_started'
  | 'in_progress'
  | 'awaiting_approval'
  | 'completed'
  | 'rejected';

export interface LearningTopic {
  topic_id: number;
  progress_id: number;
  topic_order: number;
  topic_title: string;
  topic_description: string;
  is_required: boolean;
  status: TopicStatus;
  is_locked: boolean;
  submission_note: string | null;
  submitted_at: string | null;
  approved_at: string | null;
  rejection_reason: string | null;
}

export interface LearningActivity {
  id: number;
  enrollment_id: number | null;
  course_id: number | null;
  course_name: string;
  topic_id?: number | null;
  activity_type: string;
  activity_title: string;
  activity_description: string;
  created_at: string;
}

export interface EnrolledLearningCourse {
  enrollment_id: number;
  course_id: number;
  course_name: string;
  category: string;
  overview: string;
  cover_image: string | null;
  course_status: string;
  enrollment_status: string;
  enrolled_at: string;
  mentor_id: number;
  mentor_name: string;
  mentor_image: string | null;
  mentor_online_status: string;
  mentor_phone: string;
  progress_percentage: number;
  completed_topics: number;
  total_topics: number;
  remaining_topics: number;
  awaiting_topics: number;
  has_topics: boolean;
  learning_status: string;
  next_topic: string | null;
  topics: LearningTopic[];
}

export interface LearningDetail extends EnrolledLearningCourse {
  description: string;
  activities: LearningActivity[];
}

export interface LearnerSkillProgress {
  skill_id: number | null;
  skill_name: string;
  related_courses: string;
  course_count: number;
  completed_topics: number;
  total_topics: number;
  progress_percentage: number;
  learning_status: string;
  updated_at: string;
}

export interface MentorApprovalItem {
  progress_id: number;
  enrollment_id: number;
  course_id: number;
  course_name: string;
  topic_id: number;
  topic_order: number;
  topic_title: string;
  learner_id: number;
  learner_name: string;
  learner_image: string | null;
  status: 'awaiting_approval' | 'completed' | 'rejected' | string;
  submission_note: string | null;
  submitted_at: string | null;
  approved_at: string | null;
  rejection_reason: string | null;
}

export interface CommunityPost {
  post_id: string;
  author_id: number;
  post_type: string;
  user_name: string;
  user_avatar_url: string | null;
  post_title: string;
  post_content: string;
  post_image: string | null;
  like_count: number;
  comment_count: number;
  is_liked: boolean;
  timestamp: string;
}

export interface PostComment {
  comment_id: string;
  parent_comment_id: string | null;
  content: string;
  user_name: string;
  user_avatar_url: string | null;
  timestamp: string;
}

export interface HiddenPost {
  post_id: string;
  author_id: number;
  post_type: string;
  user_name: string;
  user_avatar_url: string | null;
  post_title: string;
  post_content: string;
  post_image: string | null;
  like_count: number;
  comment_count: number;
  timestamp: string;
  hidden_at: string;
}

export interface RecentlyDeletedItem {
  item_type: 'post' | 'course';
  item_id: number;
  course_type: 'created' | 'enrolled' | null;
  title: string;
  content_preview: string;
  meta_label: string;
  image_path: string | null;
  deleted_at: string;
}

export interface NotificationItem {
  id: number;
  title: string;
  message: string;
  type: string;
  target_type: string | null;
  target_id: number | null;
  is_read: boolean;
  created_at: string;
}

export interface ReviewItem {
  id: number;
  mentor_id: number;
  reviewer_id: number;
  course_id: number | null;
  rating: number;
  comment: string;
  reviewer_name: string;
  reviewer_image: string | null;
  mentor_name: string;
  course_title: string | null;
  review_type: 'received' | 'given';
  created_at: string;
}

export interface NavigationActionPayload {
  action: string;
  target_id: number | null;
  label: string;
}

export interface ChatbotMessage {
  id: string;
  text: string;
  isUser: boolean;
  isError?: boolean;
  navigationAction?: NavigationActionPayload | null;
  timestamp: string;
}

export interface ApiResult<T = unknown> {
  ok: boolean;
  message: string;
  data: T;
  raw?: Record<string, unknown>;
}
