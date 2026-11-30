import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import './AuthPage.css';
import { API_URL } from './config.js';

// Подключаю страницу авторизации к API образовательной платформы.

// Проверяю формат электронной почты перед отправкой запроса.
function isValidEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim());
}

// Рисую иконку глаза без дополнительных библиотек.
function EyeIcon({ visible }) {
    return (
        <svg
            width="21"
            height="21"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.7"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
        >
            {visible ? (
                <>
                    <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
                    <circle cx="12" cy="12" r="3" />
                </>
            ) : (
                <>
                    <path d="m3 3 18 18" />
                    <path d="M10.6 5.1A10.7 10.7 0 0 1 12 5c6.4 0 10 7 10 7a16 16 0 0 1-3 3.7" />
                    <path d="M6.2 6.2C3.5 8.1 2 12 2 12s3.6 7 10 7a10 10 0 0 0 4-.8" />
                    <path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" />
                </>
            )}
        </svg>
    );
}

export default function AuthPage() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const isChildRegistration = searchParams.get('registerChild') === '1';

    // Открываю регистрацию ученика по приглашению из родительского кабинета.
    const [isRegister, setIsRegister] = useState(isChildRegistration);

    // Храню введённые пользователем данные формы.
    const [form, setForm] = useState({
        fullName: '',
        email: '',
        password: '',
        role: 'STUDENT',
    });

    // Управляю отображением пароля и состоянием запроса.
    const [showPassword, setShowPassword] = useState(false);
    const [error, setError] = useState('');
    const [isLoading, setIsLoading] = useState(false);

    // Обновляю только то поле, которое изменил пользователь.
    function handleChange(event) {
        const { name, value } = event.target;

        setForm((current) => ({
            ...current,
            [name]: value,
        }));

        setError('');
    }

    // Проверяю введённые данные до обращения к серверу.
    function validateForm() {
        if (isRegister && !form.fullName.trim()) {
            return 'Укажи своё имя.';
        }

        if (!isValidEmail(form.email)) {
            return 'Введи корректный адрес электронной почты.';
        }

        if (form.password.length < 8) {
            return 'Пароль должен содержать не менее 8 символов.';
        }

        if (form.password.length > 72) {
            return 'Пароль не должен превышать 72 символа.';
        }

        if (/\s/.test(form.password)) {
            return 'Пароль не должен содержать пробелы.';
        }

        return '';
    }

    // Отправляю данные в существующий backend.
    async function handleSubmit(event) {
        event.preventDefault();
        setError('');

        const validationError = validateForm();

        if (validationError) {
            setError(validationError);
            return;
        }

        setIsLoading(true);

        try {
            const endpoint = isRegister
                ? '/auth/register'
                : '/auth/login';

            const payload = isRegister
                ? {
                    fullName: form.fullName.trim(),
                    email: form.email.trim(),
                    password: form.password,
                    role: isChildRegistration ? 'STUDENT' : form.role,
                }
                : {
                    email: form.email.trim(),
                    password: form.password,
                };

            const response = await fetch(`${API_URL}${endpoint}`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify(payload),
            });

            const data = await response.json().catch(() => ({}));

            // Показываю сообщение сервера, если запрос не прошёл.
            if (!response.ok) {
                throw new Error(
                    data.message ||
                    data.detail ||
                    'Не удалось выполнить запрос. Проверь данные и попробуй ещё раз.'
                );
            }

            // Сохраняю токен и данные пользователя, полученные от сервера.
            if (!data.token) {
                throw new Error('Сервер не вернул токен авторизации.');
            }

            const user = {
                userId: data.userId,
                email: data.email,
                fullName: data.fullName,
                role: data.role,
            };

            if (isChildRegistration) {
                const parentToken = sessionStorage.getItem('edupath_parent_token');
                const parentUser = sessionStorage.getItem('edupath_parent_user');
                if (!parentToken) {
                    throw new Error('Не удалось восстановить родительский кабинет. Войдите в аккаунт родителя и повторите регистрацию ребёнка.');
                }

                const linkResponse = await fetch(`${API_URL}/profile/link-student`, {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        Authorization: `Bearer ${parentToken}`,
                    },
                    body: JSON.stringify({ studentEmail: data.email }),
                });
                const linkData = await linkResponse.json().catch(() => ({}));
                if (!linkResponse.ok) {
                    throw new Error(linkData.message || linkData.detail || 'Аккаунт ребёнка создан, но не удалось связать его с родительским кабинетом. Вернитесь в кабинет и привяжите ученика по email.');
                }

                localStorage.setItem('edupath_token', parentToken);
                if (parentUser) localStorage.setItem('edupath_user', parentUser);
                if (linkData?.id != null) {
                    sessionStorage.setItem('edupath_parent_selected_child', String(linkData.id));
                }
                sessionStorage.removeItem('edupath_cabinet_page');
                sessionStorage.removeItem('edupath_cabinet_course');
                sessionStorage.removeItem('edupath_cabinet_lesson');
                sessionStorage.removeItem('edupath_parent_token');
                sessionStorage.removeItem('edupath_parent_user');
                navigate('/app', { replace: true });
                return;
            }

            localStorage.setItem('edupath_token', data.token);
            localStorage.setItem('edupath_user', JSON.stringify(user));

            // Направляю администратора в админ-панель, остальных — в личный кабинет.
            const destination = data.role === 'ADMIN' ? '/admin' : '/app';

            navigate(destination, { replace: true });
        } catch (requestError) {
            setError(
                requestError.message ||
                'Не удалось подключиться к серверу. Проверь, запущен ли backend.'
            );
        } finally {
            setIsLoading(false);
        }
    }

    // Переключаюсь между формами входа и регистрации.
    function toggleForm() {
        setIsRegister((current) => !current);
        setShowPassword(false);
        setError('');
    }

    return (
        <main className="auth-page">
            <section className="auth-card">
                <Link to="/" className="auth-brand">
                    <span className="auth-brand-mark">П</span>
                    <span>
                        <strong>Путь знаний</strong>
                        <small>Образовательная платформа</small>
                    </span>
                </Link>

                <div className="auth-heading">
                    <span className="auth-eyebrow">
                        ТВОЙ ПУТЬ К НОВЫМ ЗНАНИЯМ
                    </span>

                    <h1>
                        {isChildRegistration
                            ? 'Регистрация ребёнка'
                            : isRegister ? 'Создай аккаунт' : 'С возвращением!'}
                    </h1>

                    <p>
                        {isChildRegistration
                            ? 'Создайте отдельный аккаунт ученика. После регистрации он автоматически появится в вашем родительском кабинете.'
                            : isRegister
                                ? 'Зарегистрируйся, чтобы начать обучение.'
                                : 'Войди, чтобы продолжить обучение.'}
                    </p>
                </div>

                <form
                    className="auth-form"
                    onSubmit={handleSubmit}
                    noValidate
                >
                    {isRegister && (
                        <>
                            <label htmlFor="auth-fullName">Имя</label>
                            <input
                                id="auth-fullName"
                                name="fullName"
                                type="text"
                                autoComplete="name"
                                maxLength={100}
                                placeholder="Как тебя зовут?"
                                value={form.fullName}
                                onChange={handleChange}
                                required
                            />

                            {!isChildRegistration && (
                                <>
                                    <label htmlFor="auth-role">Тип аккаунта</label>
                                    <select
                                        id="auth-role"
                                        name="role"
                                        value={form.role}
                                        onChange={handleChange}
                                        required
                                    >
                                        <option value="STUDENT">Ученик</option>
                                        <option value="PARENT">Родитель</option>
                                    </select>
                                </>
                            )}
                            {isChildRegistration && (
                                <p className="auth-child-registration-note">Аккаунт будет создан с ролью «Ученик» и сразу привязан к вашему профилю родителя.</p>
                            )}
                        </>
                    )}

                    <label htmlFor="auth-email">Электронная почта</label>
                    <input
                        id="auth-email"
                        name="email"
                        type="email"
                        autoComplete="email"
                        maxLength={100}
                        placeholder="name@example.com"
                        value={form.email}
                        onChange={handleChange}
                        required
                    />

                    <label htmlFor="auth-password">Пароль</label>
                    <div className="auth-password-field">
                        <input
                            id="auth-password"
                            name="password"
                            type={showPassword ? 'text' : 'password'}
                            autoComplete={
                                isRegister ? 'new-password' : 'current-password'
                            }
                            minLength={8}
                            maxLength={72}
                            placeholder="Не менее 8 символов"
                            value={form.password}
                            onChange={handleChange}
                            required
                        />

                        <button
                            className="auth-password-toggle"
                            type="button"
                            onClick={() => setShowPassword((current) => !current)}
                            aria-label={
                                showPassword ? 'Скрыть пароль' : 'Показать пароль'
                            }
                            title={showPassword ? 'Скрыть пароль' : 'Показать пароль'}
                            aria-pressed={showPassword}
                        >
                            <EyeIcon visible={showPassword} />
                        </button>
                    </div>

                    {isRegister && (
                        <p className="auth-password-hint">
                            Используй пароль длиной не менее 8 символов.
                        </p>
                    )}

                    {error && (
                        <p className="auth-error" role="alert">
                            {error}
                        </p>
                    )}

                    <button
                        className="auth-submit"
                        type="submit"
                        disabled={isLoading}
                    >
                        {isLoading
                            ? 'Подождите...'
                            : isRegister
                                ? 'Зарегистрироваться'
                                : 'Войти'}
                    </button>
                </form>

                {!isChildRegistration ? (
                    <div className="auth-switch">
                        {isRegister ? 'Уже есть аккаунт?' : 'Ещё нет аккаунта?'}

                        <button type="button" onClick={toggleForm}>
                            {isRegister ? 'Войти' : 'Зарегистрироваться'}
                        </button>
                    </div>
                ) : (
                    <button
                        type="button"
                        className="auth-child-cancel"
                        onClick={() => {
                            sessionStorage.removeItem('edupath_parent_token');
                            sessionStorage.removeItem('edupath_parent_user');
                            navigate('/app');
                        }}
                    >
                        Вернуться в родительский кабинет
                    </button>
                )}

                <Link to="/" className="auth-back">
                    ← Вернуться на сайт
                </Link>
            </section>
        </main>
    );
}
