import { useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';

export default function OAuth2Redirect() {
    const navigate = useNavigate();
    const location = useLocation();

    useEffect(() => {
        const params = new URLSearchParams(location.search);
        const token = params.get('token');

        if (token) {
            localStorage.setItem('token', token);
            // You might need to fetch user details or update auth context
            navigate('/');
        } else {
            navigate('/login');
        }
    }, [navigate, location]);

    return <div className="h-screen flex items-center justify-center">Logging you in...</div>;
}
