
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import AdminAssignmentReview from './AdminAssignmentReview';
import './TeacherReviewPage.css';
import { API_URL } from './config.js';

// Открываю преподавателю отдельный кабинет проверки домашних заданий.
export default function TeacherReviewPage() {
    const navigate = useNavigate();
    const [ready, setReady] = useState(false);

    useEffect(() => {
        const token = localStorage.getItem('edupath_token');

        if (!token) {
            navigate('/login', { replace: true });
            return;
        }

        let active = true;

        // Проверяю право сотрудника на просмотр и проверку работ.
        fetch(`${API_URL}/profile`, {
            headers: { Authorization: `Bearer ${token}` },
        })
            .then(async response => {
                if (!response.ok) {
                    throw new Error('Не удалось проверить права доступа');
                }
                return response.json();
            })
            .then(profile => {
                if (!active) return;

                const allowed = profile.role === 'ADMIN'
                    || (Array.isArray(profile.adminPermissions)
                        && profile.adminPermissions.includes('MANAGE_ASSIGNMENTS'));

                if (!allowed) {
                    navigate('/app', { replace: true });
                    return;
                }

                setReady(true);
            })
            .catch(() => {
                if (active) {
                    navigate('/login', { replace: true });
                }
            });

        return () => {
            active = false;
        };
    }, [navigate]);

    if (!ready) {
        return (
            <p className="teacher-review-page__loading">
                Проверяю авторизацию…
            </p>
        );
    }

    return (
        <main className="teacher-review-page">
            <header className="teacher-review-page__header">
                <div className="teacher-review-page__brand">
                    <strong>Путь знаний</strong>
                    <span>Кабинет преподавателя</span>
                </div>

                <button
                    type="button"
                    onClick={() => navigate('/')}
                    className="teacher-review-page__home-button"
                >
                    На главную
                </button>
            </header>

            <AdminAssignmentReview />
        </main>
    );
}
