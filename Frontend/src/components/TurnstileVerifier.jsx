import { useEffect, useRef } from 'react';
import api from '../api/axios';
import toast from 'react-hot-toast';

const TURNSTILE_SITE_KEY = 'YOUR_CLOUDFLARE_SITE_KEY'; // Replace with your actual Site Key

export default function TurnstileVerifier() {
    const containerRef = useRef(null);

    useEffect(() => {
        if (!window.turnstile) {
            console.warn("Turnstile script not loaded yet.");
            return;
        }

        // ✅ Render the invisible widget
        const widgetId = window.turnstile.render(containerRef.current, {
            sitekey: TURNSTILE_SITE_KEY,
            size: 'invisible', // ✅ Invisible mode for page-load verification
            callback: async (token) => {
                try {
                    // Send the token to your backend for verification
                    await api.post('/auth/verify-captcha', { turnstileToken: token });
                    console.log("Turnstile verification successful");
                } catch (error) {
                    toast.error("Security check failed. Please refresh.");
                }
            },
            'error-callback': () => {
                console.error("Turnstile error occurred");
            },
            'expired-callback': () => {
                // Token expired, you might want to re-render
                window.turnstile.reset(widgetId);
            }
        });

        return () => {
            if (window.turnstile) {
                window.turnstile.remove(widgetId);
            }
        };
    }, []);

    return <div ref={containerRef} style={{ display: 'none' }} />;
}
