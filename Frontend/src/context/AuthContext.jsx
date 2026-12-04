import { createContext, useContext, useEffect, useState } from 'react'
import api from '../api/axios'
import { session } from '../api/session'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
    const [user, setUser] = useState(null)
    const [isAuthenticated, setIsAuthenticated] = useState(false)
    const [loading, setLoading] = useState(true)

    useEffect(() => {
        const initializeAuth = async () => {
            const token = session.getToken()
            if (!token) { setLoading(false); return }

            try {
                const { data } = await api.get('/auth/me')
                setUser(data)
                setIsAuthenticated(true)
                session.set(session.getToken(), session.getRefreshToken(), data)
            } catch (err) {
                // ✅ FIX: Only clear session if it's a real auth error, not a network blip
                if (err.response?.status === 401 || err.response?.status === 403) {
                    session.clear()
                    setUser(null)
                    setIsAuthenticated(false)
                }
            } finally { setLoading(false) }
        }

        initializeAuth()
    }, [])

    const login = async (email, password, turnstileToken) => {
        const { data } = await api.post('/auth/login', {
            email,
            password,
            turnstileToken // ✅ Include the token
        });
        session.set(data.token, data.refreshToken, data);
        setUser(data);
        setIsAuthenticated(true);
        return data;
    };

    const register = async (formData, turnstileToken) => {
        const { data } = await api.post('/auth/register', {
            ...formData,
            turnstileToken // ✅ Include the token
        });
        session.set(data.token, data.refreshToken, data);
        setUser(data);
        setIsAuthenticated(true);
        return data;
    };

    const logout = () => {
        session.clear()
        setUser(null)
        setIsAuthenticated(false)
    }

    // ─── ✅ NEW: Re-fetch /auth/me and update context + sessionStorage ───
    const refreshProfile = async () => {
        const token = session.getToken()
        if (!token) throw new Error('No active session')

        const { data } = await api.get('/auth/me')
        setUser(data)
        setIsAuthenticated(true)

        // MUST pass the existing refresh token back to session.set
        session.set(token, session.getRefreshToken(), data)
        return data
    }

    const isAdminPanelUser = user?.role === 'ROLE_ADMIN' || user?.role === 'ROLE_SUBADMIN'

    return (
        <AuthContext.Provider value={{
            user,
            isAuthenticated,
            loading,
            login,
            register,
            logout,
            refreshProfile,       // ✅ Now provided
            isAdminPanelUser
        }}>
            {!loading && children}
        </AuthContext.Provider>
    )
}

export const useAuth = () => useContext(AuthContext)
