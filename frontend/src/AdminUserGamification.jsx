import { useCallback, useEffect, useState } from 'react';
import './AdminUserGamification.css';
import { API_URL } from './config.js';


// Получаю и изменяю игровой прогресс выбранного ученика.
export default function AdminUserGamification({ userId }) {
    const [profile, setProfile] = useState(null);
    const [days, setDays] = useState('7');
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [message, setMessage] = useState('');
    const [error, setError] = useState('');

    const request = useCallback(async (url, options = {}) => {
        const token = localStorage.getItem('edupath_token');
        const headers = { ...options.headers };

        if (token) headers.Authorization = `Bearer ${token}`;
        if (options.body) headers['Content-Type'] = 'application/json';

        const response = await fetch(url, { ...options, headers });

        if (!response.ok) {
            const text = await response.text();
            let detail = text;

            try {
                detail = JSON.parse(text).message || text;
            } catch {
                // Сохраняю исходный текст ошибки сервера.
            }

            throw new Error(detail || `Ошибка ${response.status}`);
        }

        if (response.status === 204) return null;

        const text = await response.text();
        return text ? JSON.parse(text) : null;
    }, []);

    const loadProfile = useCallback(async () => {
        setLoading(true);
        setError('');

        try {
            const data = await request(
                `${API_URL}/admin/gamification/users/${userId}`
            );
            setProfile(data);
            setDays(String(Math.max(1, data?.lastResetStreak || data?.currentStreak || 7)));
        } catch (requestError) {
            setError(`Не удалось загрузить игровой прогресс: ${requestError.message}`);
        } finally {
            setLoading(false);
        }
    }, [request, userId]);

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (active) loadProfile();
        });

        return () => {
            active = false;
        };
    }, [loadProfile]);

    async function grantFreeze() {
        if (saving || !profile || profile.streakFreezeCount >= 2) return;

        setSaving(true);
        setMessage('');
        setError('');

        try {
            const data = await request(
                `${API_URL}/admin/gamification/users/${userId}/freezes`,
                { method: 'POST' }
            );
            setProfile(data);
            setMessage('Заморозка серии начислена.');
        } catch (requestError) {
            setError(requestError.message);
        } finally {
            setSaving(false);
        }
    }

    async function restoreStreak(event) {
        event.preventDefault();

        const value = Number(days);

        if (!Number.isInteger(value) || value < 1 || value > 100000) {
            setError('Укажи количество дней от 1 до 100000.');
            return;
        }

        if (!window.confirm(`Восстановить ученику серию в ${value} дн.?`)) {
            return;
        }

        setSaving(true);
        setMessage('');
        setError('');

        try {
            const data = await request(
                `${API_URL}/admin/gamification/users/${userId}/streak`,
                {
                    method: 'PUT',
                    body: JSON.stringify({ days: value })
                }
            );
            setProfile(data);
            setDays(String(data.currentStreak));
            setMessage(`Серия восстановлена: ${data.currentStreak} дн.`);
        } catch (requestError) {
            setError(requestError.message);
        } finally {
            setSaving(false);
        }
    }

    if (loading) {
        return <div className="admin-gamification"><p>Загружаю игровой прогресс...</p></div>;
    }

    return (
        <section className="admin-gamification">
            <div className="admin-gamification-heading">
                <div>
                    <h3>Игровой прогресс ученика</h3>
                    <p>Здесь можно поддержать ученика, если он пропустил занятия по уважительной причине.</p>
                </div>
                <button
                    type="button"
                    className="admin-gamification-refresh"
                    onClick={loadProfile}
                    disabled={saving}
                >
                    Обновить
                </button>
            </div>

            {error && <p className="admin-gamification-error" role="alert">{error}</p>}
            {message && <p className="admin-gamification-success" role="status">{message}</p>}

            {profile && (
                <>
                    <div className="admin-gamification-stats">
                        <div className="admin-gamification-stat">
                            <span>Текущая серия</span>
                            <strong>🔥 {profile.currentStreak} дн.</strong>
                        </div>
                        <div className="admin-gamification-stat">
                            <span>Рекорд серии</span>
                            <strong>🏆 {profile.longestStreak} дн.</strong>
                        </div>
                        <div className="admin-gamification-stat">
                            <span>Заморозки</span>
                            <strong>🧊 {profile.streakFreezeCount}/2</strong>
                        </div>
                        <div className="admin-gamification-stat">
                            <span>Всего опыта</span>
                            <strong>⭐ {profile.totalXp} XP</strong>
                        </div>
                    </div>

                    <div className="admin-gamification-actions">
                        <article className="admin-gamification-action">
                            <div>
                                <h4>Начислить заморозку</h4>
                                <p>Добавляет одну заморозку. Одновременно у ученика может быть не больше двух.</p>
                            </div>
                            <button
                                type="button"
                                onClick={grantFreeze}
                                disabled={saving || profile.streakFreezeCount >= 2}
                            >
                                {profile.streakFreezeCount >= 2
                                    ? 'Уже максимум'
                                    : saving ? 'Сохраняю...' : '+ Начислить заморозку'}
                            </button>
                        </article>

                        <article className="admin-gamification-action">
                            <div>
                                <h4>Восстановить серию</h4>
                                <p>Установит текущую серию на указанное количество дней. Опыт и уроки при этом не начисляются.</p>
                            </div>
                            <form onSubmit={restoreStreak}>
                                <label htmlFor="admin-gamification-days">Количество дней серии</label>
                                {profile.lastResetStreak > 0 && (
                                    <p>Последняя серия до автоматического сброса: {profile.lastResetStreak} дн. Значение подставлено автоматически.</p>
                                )}
                                <input
                                    id="admin-gamification-days"
                                    type="number"
                                    min="1"
                                    max="100000"
                                    step="1"
                                    value={days}
                                    onChange={event => setDays(event.target.value)}
                                    required
                                />
                                <button type="submit" disabled={saving}>
                                    {saving ? 'Сохраняю...' : 'Восстановить серию'}
                                </button>
                            </form>
                        </article>
                    </div>

                    <p className="admin-gamification-note">
                        Восстановление серии не отмечает занятия пройденными и не добавляет XP.
                    </p>
                </>
            )}
        </section>
    );
}
