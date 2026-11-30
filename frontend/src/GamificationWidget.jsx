
import { useEffect, useState } from 'react';

import './GamificationWidget.css';
import { API_URL } from './config.js';


function readToken() {
    return localStorage.getItem('edupath_token');
}

function getLevelTitle(level) {
    if (level >= 20) return 'Легенда знаний';
    if (level >= 10) return 'Мастер обучения';
    if (level >= 5) return 'Знаток';
    if (level >= 2) return 'Исследователь';
    return 'Начинающий';
}

export default function GamificationWidget() {
    const [data, setData] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        let cancelled = false;

        async function loadGamification() {
            try {
                const token = readToken();

                if (!token) {
                    throw new Error('Необходимо войти в аккаунт');
                }

                const response = await fetch(`${API_URL}/gamification/me`, {
                    headers: {
                        Authorization: `Bearer ${token}`,
                    },
                });

                const result = await response.json().catch(() => null);

                if (!response.ok) {
                    throw new Error(
                        result?.message ||
                        result?.detail ||
                        'Не удалось загрузить прогресс'
                    );
                }

                if (!cancelled) {
                    setData(result);
                    setError('');
                }
            } catch (e) {
                if (!cancelled) {
                    setError(e.message || 'Ошибка загрузки');
                }
            } finally {
                if (!cancelled) {
                    setLoading(false);
                }
            }
        }

        loadGamification();

        return () => {
            cancelled = true;
        };
    }, []);

    if (loading) {
        return (
            <section className="gamification-widget gamification-loading">
                <div className="gamification-skeleton gamification-skeleton-main" />

                <div className="gamification-skeleton-row">
                    <div className="gamification-skeleton" />
                    <div className="gamification-skeleton" />
                    <div className="gamification-skeleton" />
                </div>
            </section>
        );
    }

    if (error || !data) {
        return (
            <section className="gamification-widget gamification-error">
                <div className="gamification-error-icon">✦</div>

                <div>
                    <strong>Учебный прогресс</strong>
                    <p>{error || 'Данные пока недоступны'}</p>
                </div>
            </section>
        );
    }

    const totalXp = Math.max(0, Number(data.totalXp) || 0);
    const level = Math.max(1, Number(data.level) || 1);
    const xpToNextLevel = Math.max(0, Number(data.xpToNextLevel) || 100);
    const dailyXp = Math.max(0, Number(data.dailyXp) || 0);
    const dailyGoalXp = Math.max(1, Number(data.dailyGoalXp) || 10);

    const currentStreak = Math.max(0, Number(data.currentStreak) || 0);
    const longestStreak = Math.max(0, Number(data.longestStreak) || 0);

    const streakFreezeCount = Math.min(
        2,
        Math.max(0, Number(data.streakFreezeCount) || 0)
    );

    const streakFrozen = Boolean(data.streakFrozen);
    const xpInLevel = totalXp % 100;
    const levelProgress = Math.min(100, xpInLevel);
    const dailyProgress = Math.min(
        100,
        (dailyXp / dailyGoalXp) * 100
    );

    const freezeTooltip =
        'Одна заморозка защищает от одного пропущенного учебного дня. ' +
        'Первая заморозка даётся бесплатно. За рекорд серии в 7, 14, 21 и последующие дни можно получить ещё одну. ' +
        'Максимум — 2 заморозки.';

    return (
        <section className="gamification-widget">
            <div className="gamification-top">
                <div className="gamification-level">
                    <div className="gamification-level-icon">🏆</div>

                    <div>
                        <span className="gamification-eyebrow">
                            УРОВЕНЬ {level}
                        </span>

                        <h2>{getLevelTitle(level)}</h2>
                    </div>
                </div>

                <div className="gamification-xp">
                    <span className="gamification-xp-icon">⚡</span>
                    <strong>{totalXp.toLocaleString('ru-RU')}</strong>
                    <span>XP</span>
                </div>
            </div>

            <div className="gamification-level-progress">
                <div className="gamification-progress-labels">
                    <span>Прогресс уровня</span>
                    <strong>{xpInLevel} / 100 XP</strong>
                </div>

                <div className="gamification-progress-track">
                    <div
                        className="gamification-progress-fill"
                        style={{ width: `${levelProgress}%` }}
                    />
                </div>

                <span className="gamification-next-level">
                    Ещё {xpToNextLevel} XP до следующего уровня
                </span>
            </div>

            <div className="gamification-stats">
                <div className="gamification-stat gamification-streak">
                    <div className="gamification-stat-icon">
                        {streakFrozen ? '🧊' : '🔥'}
                    </div>

                    <div>
                        <strong>{currentStreak}</strong>
                        <span>учебных дней подряд</span>
                    </div>

                    <div className="gamification-streak-meta">
                        <small>Рекорд: {longestStreak}</small>

                        <small
                            className="gamification-freeze-info"
                            tabIndex={0}
                            aria-label={freezeTooltip}
                            data-tooltip={freezeTooltip}
                        >
                            🧊 {streakFreezeCount}/2 заморозки
                        </small>
                    </div>
                </div>

                <div className="gamification-stat gamification-daily">
                    <div className="gamification-stat-icon">🎯</div>

                    <div>
                        <strong>
                            {dailyXp} / {dailyGoalXp}
                        </strong>

                        <span>XP за сегодня</span>
                    </div>

                    <small>
                        {data.dailyGoalCompleted
                            ? 'Цель выполнена!'
                            : 'Дневная цель'}
                    </small>
                </div>
            </div>

            {streakFrozen && (
                <p
                    className="gamification-streak-message"
                    style={{
                        margin: '10px 0 0',
                        fontSize: '13px',
                        lineHeight: 1.5,
                        color: '#64748b',
                    }}
                >
                    {data.streakMessage || 'Пройди занятие, чтобы восстановить серию'}
                </p>
            )}

            <div className="gamification-daily-progress">
                <div className="gamification-progress-track">
                    <div
                        className="gamification-progress-fill gamification-daily-fill"
                        style={{ width: `${dailyProgress}%` }}
                    />
                </div>

                <p>
                    {data.dailyGoalCompleted
                        ? 'Отличная работа! Дневная цель достигнута.'
                        : `Заработай ещё ${Math.max(0, dailyGoalXp - dailyXp)} XP, чтобы выполнить цель.`}
                </p>
            </div>
        </section>
    );
}
