import { useEffect, useState } from 'react';

import './StudentAchievements.css';
import { API_URL } from './config.js';


function readToken() {
    return localStorage.getItem('edupath_token');
}

function formatEarnedDate(value) {
    if (!value) {
        return '';
    }

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) {
        return '';
    }

    return date.toLocaleDateString('ru-RU', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
    });
}

export default function StudentAchievements() {
    const [achievements, setAchievements] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        let cancelled = false;

        async function loadAchievements() {
            try {
                const token = readToken();

                if (!token) {
                    throw new Error('Необходимо войти в аккаунт');
                }

                const response = await fetch(
                    `${API_URL}/gamification/achievements`,
                    {
                        headers: {
                            Authorization: `Bearer ${token}`,
                        },
                    }
                );

                const result = await response.json().catch(() => null);

                if (!response.ok) {
                    throw new Error(
                        result?.message ||
                        result?.detail ||
                        'Не удалось загрузить достижения'
                    );
                }

                if (!cancelled) {
                    setAchievements(Array.isArray(result) ? result : []);
                    setError('');
                }
            } catch (e) {
                if (!cancelled) {
                    setError(e.message || 'Ошибка загрузки достижений');
                }
            } finally {
                if (!cancelled) {
                    setLoading(false);
                }
            }
        }

        loadAchievements();

        return () => {
            cancelled = true;
        };
    }, []);

    if (loading) {
        return (
            <section className="student-achievements">
                <div className="student-achievements-heading">
                    <div>
                        <span className="student-achievements-eyebrow">
                            ТВОИ УСПЕХИ
                        </span>
                        <h2>Достижения</h2>
                    </div>
                </div>

                <div className="student-achievements-grid">
                    {[1, 2, 3, 4, 5, 6].map((item) => (
                        <div
                            className="achievement-skeleton"
                            key={item}
                        />
                    ))}
                </div>
            </section>
        );
    }

    if (error) {
        return (
            <section className="student-achievements">
                <div className="student-achievements-error">
                    <span>🏅</span>
                    <div>
                        <strong>Достижения</strong>
                        <p>{error}</p>
                    </div>
                </div>
            </section>
        );
    }

    const earnedCount = achievements.filter(
        (achievement) => achievement.earned
    ).length;

    return (
        <section className="student-achievements">
            <div className="student-achievements-heading">
                <div>
                    <span className="student-achievements-eyebrow">
                        ТВОИ УСПЕХИ
                    </span>
                    <h2>Достижения</h2>
                    <p>
                        Выполняй задания, занимайся регулярно
                        и открывай новые награды.
                    </p>
                </div>

                <div className="student-achievements-counter">
                    <strong>{earnedCount}</strong>
                    <span>из {achievements.length}</span>
                    <small>открыто</small>
                </div>
            </div>

            <div className="student-achievements-grid">
                {achievements.map((achievement) => {
                    const progress = Math.max(
                        0,
                        Math.min(
                            Number(achievement.progress) || 0,
                            Number(achievement.target) || 1
                        )
                    );

                    const target = Number(achievement.target) || 1;

                    const progressPercent = Math.min(
                        100,
                        (progress / target) * 100
                    );

                    return (
                        <article
                            className={
                                `achievement-card ${
                                    achievement.earned
                                        ? 'achievement-card-earned'
                                        : 'achievement-card-locked'
                                }`
                            }
                            key={achievement.code}
                        >
                            <div className="achievement-card-top">
                                <div className="achievement-icon">
                                    {achievement.icon}
                                </div>

                                <span className="achievement-status">
                                    {achievement.earned
                                        ? '✓ Получено'
                                        : 'В процессе'}
                                </span>
                            </div>

                            <h3>{achievement.title}</h3>

                            <p className="achievement-description">
                                {achievement.description}
                            </p>

                            {achievement.earned ? (
                                <div className="achievement-earned-date">
                                    <span>✦</span>
                                    Получено {formatEarnedDate(
                                        achievement.earnedAt
                                    )}
                                </div>
                            ) : (
                                <div className="achievement-progress">
                                    <div className="achievement-progress-label">
                                        <span>Прогресс</span>
                                        <strong>
                                            {progress} / {target}
                                        </strong>
                                    </div>

                                    <div className="achievement-progress-track">
                                        <div
                                            className="achievement-progress-fill"
                                            style={{
                                                width: `${progressPercent}%`,
                                            }}
                                        />
                                    </div>
                                </div>
                            )}
                        </article>
                    );
                })}
            </div>

            {achievements.length === 0 && (
                <p className="student-achievements-empty">
                    Достижения появятся здесь, когда ты начнёшь обучение.
                </p>
            )}
        </section>
    );
}
