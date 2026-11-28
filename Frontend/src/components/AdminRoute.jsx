import { Navigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

export default function AdminRoute({ children }) {
    // FIXED: Use isAdminPanelUser and loading
    const { isAuthenticated, isAdminPanelUser, loading } = useAuth()

    // Wait for AuthContext to finish checking the token
    if (loading) return null;

    if (!isAuthenticated) return <Navigate to="/login" replace />
    if (!isAdminPanelUser) return <Navigate to="/" replace />

    return children
}
