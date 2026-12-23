import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { ToastProvider } from './context/ToastContext';
import { AppLayout } from './layouts/AppLayout';
import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { ForgotPasswordPage } from './pages/auth/ForgotPasswordPage';
import { DashboardPage } from './pages/dashboard/DashboardPage';
import { MentorsPage } from './pages/mentors/MentorsPage';
import { MentorDetailPage } from './pages/mentors/MentorDetailPage';
import { CourseDetailPage } from './pages/courses/CourseDetailPage';
import { MyCoursesPage } from './pages/courses/MyCoursesPage';
import { MyLearningsPage } from './pages/learnings/MyLearningsPage';
import { LearningDetailPage } from './pages/learnings/LearningDetailPage';
import { MentorApprovalsPage } from './pages/learnings/MentorApprovalsPage';
import { CommunityPage } from './pages/community/CommunityPage';
import { HiddenPostsPage } from './pages/community/HiddenPostsPage';
import { PostDetailPage } from './pages/community/PostDetailPage';
import { RecentlyDeletedPage } from './pages/recently-deleted/RecentlyDeletedPage';
import { NotificationsPage } from './pages/notifications/NotificationsPage';
import { ProfilePage } from './pages/profile/ProfilePage';
import { EditProfilePage } from './pages/profile/EditProfilePage';
import { SettingsPage } from './pages/settings/SettingsPage';
import { ChangePasswordPage } from './pages/settings/ChangePasswordPage';
import { HelpFeedbackPage } from './pages/settings/HelpFeedbackPage';
import { AboutAppPage } from './pages/settings/AboutAppPage';
import { AssistantPage } from './pages/assistant/AssistantPage';

const ProtectedRoute: React.FC<{ children: React.ReactElement }> = ({ children }) => {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  return children;
};

const GuestRoute: React.FC<{ children: React.ReactElement }> = ({ children }) => {
  const { user } = useAuth();
  if (user) return <Navigate to="/" replace />;
  return children;
};

export const App: React.FC = () => (
  <ThemeProvider>
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter>
          <Routes>
            {/* Public Auth Routes */}
            <Route
              path="/login"
              element={
                <GuestRoute>
                  <LoginPage />
                </GuestRoute>
              }
            />
            <Route
              path="/register"
              element={
                <GuestRoute>
                  <RegisterPage />
                </GuestRoute>
              }
            />
            <Route
              path="/forgot-password"
              element={
                <GuestRoute>
                  <ForgotPasswordPage />
                </GuestRoute>
              }
            />

            {/* Protected App Routes */}
            <Route
              element={
                <ProtectedRoute>
                  <AppLayout />
                </ProtectedRoute>
              }
            >
              <Route path="/" element={<DashboardPage />} />
              <Route path="/mentors" element={<MentorsPage />} />
              <Route path="/mentors/:mentorId" element={<MentorDetailPage />} />
              <Route path="/courses/:courseId" element={<CourseDetailPage />} />
              <Route path="/my-courses" element={<MyCoursesPage />} />
              <Route path="/learnings" element={<MyLearningsPage />} />
              <Route path="/learnings/:enrollmentId" element={<LearningDetailPage />} />
              <Route path="/mentor-approvals" element={<MentorApprovalsPage />} />
              <Route path="/community" element={<CommunityPage />} />
              <Route path="/community/hidden" element={<HiddenPostsPage />} />
              <Route path="/community/:postId" element={<PostDetailPage />} />
              <Route path="/recently-deleted" element={<RecentlyDeletedPage />} />
              <Route path="/notifications" element={<NotificationsPage />} />
              <Route path="/profile" element={<ProfilePage />} />
              <Route path="/profile/edit" element={<EditProfilePage />} />
              <Route path="/settings" element={<SettingsPage />} />
              <Route path="/settings/change-password" element={<ChangePasswordPage />} />
              <Route path="/settings/help" element={<HelpFeedbackPage />} />
              <Route path="/settings/about" element={<AboutAppPage />} />
              <Route path="/assistant" element={<AssistantPage />} />
            </Route>

            {/* Fallback */}
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  </ThemeProvider>
);

export default App;
