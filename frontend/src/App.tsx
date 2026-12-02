import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider } from "./auth/AuthContext";
import { ProtectedRoute } from "./auth/ProtectedRoute";
import { AppLayout } from "./components/AppLayout";
import { BadgeToastProvider } from "./components/BadgeToast";
import { PageState } from "./components/PageState";
import "./i18n";

const queryClient = new QueryClient();
const HomePage = lazy(async () => {
  const module = await import("./pages/HomePage");
  return { default: module.HomePage };
});
const LibraryPage = lazy(async () => {
  const module = await import("./pages/LibraryPage");
  return { default: module.LibraryPage };
});
const StudentHome = lazy(() => import("./pages/student/Home"));
const MyAssignments = lazy(() => import("./pages/student/MyAssignments"));
const BookDetail = lazy(() => import("./pages/student/BookDetail"));
const BookReader = lazy(() => import("./pages/student/BookReader"));
const Login = lazy(() => import("./pages/auth/Login"));
const Register = lazy(() => import("./pages/auth/Register"));
const TeacherDashboard = lazy(() => import("./pages/teacher/Dashboard"));
const TeacherClasses = lazy(() => import("./pages/teacher/Classes"));
const TeacherClassDetail = lazy(() => import("./pages/teacher/ClassDetail"));
const TeacherAssignBook = lazy(() => import("./pages/teacher/AssignBook"));
const TeacherStudentProgress = lazy(() => import("./pages/teacher/StudentProgress"));
const TeacherQuizBuilder = lazy(() => import("./pages/teacher/QuizBuilder"));
const StudentQuiz = lazy(() => import("./pages/student/Quiz"));
const StudentBadges = lazy(() => import("./pages/student/Badges"));
const Leaderboards = lazy(() => import("./pages/student/Leaderboards"));
const AdminUsers = lazy(() => import("./pages/admin/Users"));
const AdminBooks = lazy(() => import("./pages/admin/Books"));
const AdminLanguages = lazy(() => import("./pages/admin/Languages"));
const AdminAuditLog = lazy(() => import("./pages/admin/AuditLog"));

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Suspense fallback={<PageState kind="loading" />}>
            <AppLayout>
              <BadgeToastProvider>
              <Routes>
                <Route path="/" element={<HomePage />} />
                <Route path="/login" element={<Login />} />
                <Route path="/register" element={<Register />} />
                <Route
                  path="/library"
                  element={
                    <ProtectedRoute roles={["STUDENT", "TEACHER", "ADMIN"]}>
                      <LibraryPage />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/student"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <StudentHome />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/assignments"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <MyAssignments />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/badges"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <StudentBadges />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/leaderboards"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <Leaderboards />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/books/:bookId"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <BookDetail />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/reader/:bookId"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <BookReader />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherDashboard />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherClasses />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes/:classId/assign"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherAssignBook />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes/:classId/quizzes"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherQuizBuilder />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes/:classId/leaderboard"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <Leaderboards />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes/:classId/students/:studentId"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherStudentProgress />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/teacher/classes/:classId"
                  element={
                    <ProtectedRoute roles={["TEACHER", "ADMIN"]}>
                      <TeacherClassDetail />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/quiz"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <StudentQuiz />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/quiz/:quizId"
                  element={
                    <ProtectedRoute roles={["STUDENT"]}>
                      <StudentQuiz />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/admin"
                  element={
                    <ProtectedRoute roles={["ADMIN"]}>
                      <Navigate to="/admin/users" replace />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/admin/users"
                  element={
                    <ProtectedRoute roles={["ADMIN"]}>
                      <AdminUsers />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/admin/books"
                  element={
                    <ProtectedRoute roles={["ADMIN"]}>
                      <AdminBooks />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/admin/languages"
                  element={
                    <ProtectedRoute roles={["ADMIN"]}>
                      <AdminLanguages />
                    </ProtectedRoute>
                  }
                />
                <Route
                  path="/admin/audit"
                  element={
                    <ProtectedRoute roles={["ADMIN"]}>
                      <AdminAuditLog />
                    </ProtectedRoute>
                  }
                />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
              </BadgeToastProvider>
            </AppLayout>
          </Suspense>
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}
