import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import ProtectedRoute from './components/ProtectedRoute';
import ApiHealthPage from './pages/ApiHealthPage';
import DashboardPage from './pages/DashboardPage';
import FeesPage from './pages/FeesPage';
import HouseholdsPage from './pages/HouseholdsPage';
import LoginPage from './pages/LoginPage';
import ProfilePage from './pages/ProfilePage';
import ResidentsPage from './pages/ResidentsPage';
import UsersAdminPage from './pages/UsersAdminPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Layout />}>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="/api-test" element={<ApiHealthPage />} />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <DashboardPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/profile"
          element={
            <ProtectedRoute>
              <ProfilePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/users"
          element={
            <ProtectedRoute requiredPermissions={['USER_MANAGE']}>
              <UsersAdminPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/households"
          element={
            <ProtectedRoute
              requiredPermissions={['HOUSEHOLD_READ', 'HOUSEHOLD_WRITE']}
            >
              <HouseholdsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/residents"
          element={
            <ProtectedRoute
              requiredPermissions={[
                'HOUSEHOLD_READ',
                'HOUSEHOLD_WRITE',
                'RESIDENT_CHANGE_WRITE',
              ]}
            >
              <ResidentsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/fees"
          element={
            <ProtectedRoute
              requiredPermissions={[
                'FEE_CONFIG',
                'PAYMENT_RECORD',
                'PAYMENT_CANCEL',
                'REPORT_VIEW',
              ]}
            >
              <FeesPage />
            </ProtectedRoute>
          }
        />
      </Route>
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}
