import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { roleHome } from '../util.js';

export default function Protected({ roles, children }) {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  if (!roles.includes(user.role)) return <Navigate to={roleHome[user.role]} replace />;
  return children;
}
