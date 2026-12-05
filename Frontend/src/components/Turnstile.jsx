import { useEffect, useRef, useState } from 'react';

export default function Turnstile({ onVerify, onExpire }) {
    const containerRef = useRef(null);
    const widgetId = useRef(null);
    const callbacks = useRef({ onVerify, onExpire });
    const [error, setError] = useState(null);

    useEffect(() => {
        callbacks.current.onVerify = onVerify;
        callbacks.current.onExpire = onExpire;
    });

    useEffect(() => {
        let checkInterval;
        let timeoutId;

        const renderWidget = () => {
            if (!window.turnstile || !containerRef.current) return;

            const siteKey = import.meta.env.VITE_TURNSTILE_SITE_KEY;
            if (!siteKey || siteKey === 'YOUR_CLOUDFLARE_SITE_KEY') {
                setError("Turnstile Site Key is missing or invalid. Check your Docker build args.");
                return;
            }

            widgetId.current = window.turnstile.render(containerRef.current, {
                sitekey: siteKey,
                theme: 'dark',
                callback: (token) => callbacks.current.onVerify(token),
                'expired-callback': () => callbacks.current.onExpire(),
                'error-callback': () => callbacks.current.onExpire(),
            });
            clearInterval(checkInterval);
            clearTimeout(timeoutId);
        };

        if (window.turnstile) {
            renderWidget();
        } else {
            // Poll for the script to load
            checkInterval = setInterval(() => {
                if (window.turnstile) renderWidget();
            }, 100);

            // Timeout after 10 seconds to prevent infinite polling
            timeoutId = setTimeout(() => {
                clearInterval(checkInterval);
                if (!window.turnstile) {
                    setError("Failed to load the security check. Please disable ad-blockers and refresh.");
                }
            }, 10000);
        }

        return () => {
            clearInterval(checkInterval);
            clearTimeout(timeoutId);
            if (window.turnstile && widgetId.current) {
                window.turnstile.remove(widgetId.current);
            }
        };
    }, []);

    if (error) {
        return (
            <div className="p-4 bg-red-900/50 border border-red-500 text-red-200 text-sm rounded text-center">
                {error}
            </div>
        );
    }

    return <div ref={containerRef} className="my-4" />;
}
