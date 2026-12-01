import { useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { session } from '../api/session';
import api from '../api/axios';

export default function OAuth2Redirect() {
    const navigate = useNavigate();
    const location = useLocation();

    useEffect(() => {
        // Tokens arrive in the URL fragment (#token=...) so they never reach server logs.
        // Fall back to the query string for compatibility with older backend builds.
        const params = new URLSearchParams(location.hash ? location.hash.substring(1) : location.search);
        // Remove tokens from the address bar / browser history right away
        window.history.replaceState(null, '', location.pathname);
        const token = params.get('token');
        const refreshToken = params.get('refreshToken');

        if (token && refreshToken) {
            // Temporarily set the token so the axios interceptor can fetch the profile
            session.setTokenOnly(token);

            // Fetch the user profile to save in context/session
            api.get('/auth/me').then(res => {
                session.set(token, refreshToken, res.data);
                // Force a full reload so AuthContext initializes with the new data
                window.location.href = '/';
            }).catch(() => {
                navigate('/login');
            });
        } else {
            navigate('/login');
        }
    }, [location, navigate]);

    return (
        <div className="h-screen flex items-center justify-center text-muted">
            Authenticating...
        </div>
    );
}
