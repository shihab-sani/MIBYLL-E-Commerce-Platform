import { useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import toast from 'react-hot-toast';
import { session } from '../api/session'; // <-- Import session

export default function OAuth2Redirect() {
    const navigate = useNavigate();
    const location = useLocation();

    useEffect(() => {
        const params = new URLSearchParams(location.search);
        const token = params.get('token');

        if (token) {
            // FIXED: Use session instead of localStorage
            session.set(token, null);

            toast.success('Successfully signed in with Google!');
            window.location.href = '/';
        } else {
            toast.error('Google login failed. Please try again.');
            navigate('/login');
        }
    }, [navigate, location]);

    return (
        <div className="h-screen flex items-center justify-center text-sm uppercase tracking-widest2 text-muted">
            Logging you in...
        </div>
    );
}
