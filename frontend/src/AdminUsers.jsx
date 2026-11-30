import { useCallback, useEffect, useMemo, useState } from 'react';
import './AdminUsers.css';
import AdminUserLearning from './AdminUserLearning';
import { API_URL } from './config.js';


const ROLE_LABELS = {
    STUDENT: 'Ученик',
    ADULT_STUDENT: 'Взрослый ученик',
    PARENT: 'Родитель',
    TEACHER: 'Преподаватель',
    MANAGER: 'Менеджер',
    LEADERSHIP: 'Руководство',
    ADMIN: 'Администратор'
};

// Настраиваю дополнительные права сотрудников.
const PERMISSION_OPTIONS = [
    { value: "MANAGE_USERS", label: "Управление учениками и родителями" },
    { value: "MANAGE_STAFF", label: "Управление сотрудниками" },
    { value: 'MANAGE_COURSES', label: 'Управление курсами' },
    { value: 'MANAGE_LESSONS', label: 'Управление уроками' },
    { value: 'MANAGE_ASSIGNMENTS', label: 'Управление заданиями' },
    { value: 'MANAGE_CRM', label: 'Доступ к CRM' },
    { value: 'MANAGE_SCHEDULES', label: 'Управление расписанием' },
    { value: 'MANAGE_COURSE_ACCESS', label: 'Управление доступом к курсам' }
];

const EMPTY_FORM = {
    lastName: '',
    firstName: '',
    patronymic: '',
    email: '',
    password: '',
    role: 'STUDENT',
    phone: '',
    telegramUsername: '',
    parentId: '',
    childIds: [],
    adminPermissions: []
};

function getStoredToken() {
    return localStorage.getItem('edupath_token');
}

async function readError(response) {
    const text = await response.text();

    if (!text) return `Ошибка запроса: ${response.status}`;

    try {
        const data = JSON.parse(text);
        return data.message || data.detail || data.error || text;
    } catch {
        return text;
    }
}

async function apiRequest(url, options = {}) {
    const token = getStoredToken();
    const headers = { ...options.headers };

    if (token) headers.Authorization = `Bearer ${token}`;

    if (options.body && !(options.body instanceof FormData)) {
        headers['Content-Type'] = 'application/json';
    }

    const response = await fetch(url, { ...options, headers });

    if (!response.ok) {
        throw new Error(await readError(response));
    }

    if (response.status === 204) return null;

    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

// Собираю ФИО пользователя из отдельных полей.
function getUserFullName(user) {
    const parts = [
        user.lastName,
        user.firstName,
        user.patronymic
    ].filter(value => value && value.trim());

    return parts.length ? parts.join(' ') : user.fullName || '';
}

// Разбираю старое поле ФИО, если отдельных полей пока нет.
function splitFullName(user) {
    if (user.lastName || user.firstName || user.patronymic) {
        return {
            lastName: user.lastName || '',
            firstName: user.firstName || '',
            patronymic: user.patronymic || ''
        };
    }

    const parts = (user.fullName || '').trim().split(/\s+/).filter(Boolean);

    return {
        lastName: parts[0] || '',
        firstName: parts[1] || '',
        patronymic: parts.slice(2).join(' ')
    };
}

// Формирую понятное название пользователя для окна подтверждения.
function getSummaryName(user) {
    return user.fullName || getUserFullName(user) || user.email || `Пользователь №${user.id}`;
}

// Исключаю базовые права роли из списка дополнительных разрешений.
function getAdditionalPermissions(permissions) {
    return (permissions || []).filter(permission =>
        PERMISSION_OPTIONS.some(option => option.value === permission)
    );
}

function AdminUsers() {
    const [users, setUsers] = useState([]);
    const [currentUserRole, setCurrentUserRole] = useState("");
    const [currentUserPermissions, setCurrentUserPermissions] = useState([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [message, setMessage] = useState('');
    const [screen, setScreen] = useState('list');
    const [editingUserId, setEditingUserId] = useState(null);
    const [form, setForm] = useState({ ...EMPTY_FORM });

    // Переключаюсь между карточкой пользователя и его обучением.
    const [learningUser, setLearningUser] = useState(null);

    const [deletionUser, setDeletionUser] = useState(null);
    const [deletionMode, setDeletionMode] = useState('single');
    const [deletionPreview, setDeletionPreview] = useState(null);
    const [deletionLoading, setDeletionLoading] = useState(false);

    // Загружаю пользователей из административного API.
    const loadUsers = useCallback(async () => {
        setLoading(true);
        setMessage('');

        try {
            const data = await apiRequest(`${API_URL}/admin/users`);
            setUsers(Array.isArray(data) ? data : []);
        } catch (error) {
            setMessage(`Не удалось загрузить пользователей: ${error.message}`);
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (!active) return;

            loadUsers();

            apiRequest(`${API_URL}/profile`)
                .then(profile => {
                    if (!active) return;

                    setCurrentUserRole(profile.role || "");
                    setCurrentUserPermissions(
                        Array.isArray(profile.adminPermissions)
                            ? profile.adminPermissions
                            : []
                    );
                })
                .catch(() => {
                    if (!active) return;

                    setCurrentUserRole("");
                    setCurrentUserPermissions([]);
                });
        });

        return () => {
            active = false;
        };
    }, [loadUsers]);

    // Ищу пользователей по ФИО, контактам, роли и семейным связям.
    const filteredUsers = useMemo(() => {
        const query = search.trim().toLocaleLowerCase('ru');

        if (!query) return users;

        return users.filter(user => {
            const childrenText = (user.children || [])
                .map(child =>
                    `${child.id} ${getSummaryName(child)} ${child.email || ''}`
                )
                .join(' ');

            const searchableText = [
                user.id,
                getUserFullName(user),
                user.email,
                user.phone,
                user.telegramUsername,
                ROLE_LABELS[user.role],
                user.role,
                user.parentId,
                childrenText
            ]
                .filter(value => value !== null && value !== undefined)
                .join(' ')
                .toLocaleLowerCase('ru');

            return searchableText.includes(query);
        });
    }, [users, search]);

    // Открываю пустую форму создания пользователя.
    const openCreateForm = () => {
        setEditingUserId(null);
        setForm({ ...EMPTY_FORM });
        setMessage('');
        setScreen('form');
    };

    // Добавляю ребёнка в список детей родителя.
    const addChild = value => {
        const childId = Number(value);

        if (!childId) return;

        setForm(previous => ({
            ...previous,
            childIds: previous.childIds.includes(childId)
                ? previous.childIds
                : [...previous.childIds, childId]
        }));
    };

    // Убираю ребёнка из списка детей родителя.
    const removeChild = childId => {
        setForm(previous => ({
            ...previous,
            childIds: previous.childIds.filter(item => item !== childId)
        }));
    };

    // Открываю форму редактирования выбранного пользователя.
    const openEditForm = user => {
        setEditingUserId(user.id);

        setForm({
            ...EMPTY_FORM,
            ...splitFullName(user),
            email: user.email || '',
            role: user.role || 'STUDENT',
            phone: user.phone || '',
            telegramUsername: (user.telegramUsername || '').replace(/^@/, ''),
            parentId: user.parentId ? String(user.parentId) : '',
            childIds: (user.children || []).map(child => child.id),
            adminPermissions: getAdditionalPermissions(user.adminPermissions)
        });

        setMessage('');
        setScreen('form');
    };

    // Открываю экран управления обучением выбранного пользователя.
    const openLearningScreen = user => {
        setLearningUser(user);
        setMessage('');
    };

    // Обновляю значение выбранного поля.
    const updateField = (field, value) => {
        setForm(previous => ({ ...previous, [field]: value }));
    };

    // Включаю или выключаю отдельное разрешение сотрудника.
    const togglePermission = (permission, checked) => {
        setForm(previous => ({
            ...previous,
            adminPermissions: checked
                ? [...new Set([...previous.adminPermissions, permission])]
                : previous.adminPermissions.filter(item => item !== permission)
        }));
    };

    // Возвращаюсь к списку пользователей.
    const returnToList = () => {
        setScreen('list');
        setEditingUserId(null);
        setForm({ ...EMPTY_FORM });
        setMessage('');
    };

    // Возвращаюсь к списку пользователей после управления обучением.
    const returnFromLearning = async () => {
        setLearningUser(null);
        setMessage('');
        await loadUsers();
    };

    // Проверяю обязательные поля и сохраняю пользователя.
    const handleSave = async event => {
        event.preventDefault();
        setMessage('');

        if (!form.lastName.trim() || !form.firstName.trim()) {
            setMessage('Укажите фамилию и имя пользователя.');
            return;
        }

        if (!form.email.trim()) {
            setMessage('Укажите email пользователя.');
            return;
        }

        if (!editingUserId && form.password.length < 8) {
            setMessage('Пароль должен содержать не менее 8 символов.');
            return;
        }

        const body = {
            lastName: form.lastName.trim(),
            firstName: form.firstName.trim(),
            patronymic: form.patronymic.trim() || null,
            fullName: [
                form.lastName.trim(),
                form.firstName.trim(),
                form.patronymic.trim()
            ].filter(Boolean).join(' '),
            email: form.email.trim().toLowerCase(),
            role: form.role,
            phone: form.phone.trim() || null,
            telegramUsername: form.telegramUsername.trim().replace(/^@/, '') || null,
            parentId: ['STUDENT', 'ADULT_STUDENT'].includes(form.role) && form.parentId
                ? Number(form.parentId)
                : null,
            childIds: form.role === 'PARENT' ? form.childIds : [],
            adminPermissions: ['TEACHER', 'MANAGER', 'LEADERSHIP'].includes(form.role)
                ? form.adminPermissions
                : []
        };

        if (!editingUserId) body.password = form.password;

        setSaving(true);

        try {
            if (editingUserId) {
                await apiRequest(`${API_URL}/admin/users/${editingUserId}`, {
                    method: 'PUT',
                    body: JSON.stringify(body)
                });
                setMessage('Изменения пользователя сохранены.');
            } else {
                await apiRequest(`${API_URL}/admin/users`, {
                    method: 'POST',
                    body: JSON.stringify(body)
                });
                setMessage('Пользователь создан.');
            }

            setScreen('list');
            setEditingUserId(null);
            setForm({ ...EMPTY_FORM });
            await loadUsers();
        } catch (error) {
            setMessage(`Не удалось сохранить пользователя: ${error.message}`);
        } finally {
            setSaving(false);
        }
    };

    // Загружаю список аккаунтов, которые затронет удаление.
    const openDeletionDialog = async user => {
        setDeletionUser(user);
        setDeletionMode('single');
        setDeletionPreview(null);
        setDeletionLoading(true);
        setMessage('');

        try {
            const preview = await apiRequest(
                `${API_URL}/admin/users/${user.id}/deletion-preview`
);
setDeletionPreview(preview);
} catch (error) {
    setMessage(`Не удалось подготовить удаление: ${error.message}`);
    setDeletionUser(null);
} finally {
    setDeletionLoading(false);
}
};

// Закрываю окно удаления без изменения данных.
const closeDeletionDialog = () => {
    if (saving) return;

    setDeletionUser(null);
    setDeletionPreview(null);
    setDeletionMode('single');
};

// Удаляю выбранный аккаунт или всю семью после подтверждения.
const confirmDelete = async () => {
    if (!deletionUser || saving || deletionLoading) return;

    const affectedUsers = deletionMode === 'family'
        ? deletionPreview?.affectedUsers || []
        : deletionPreview?.selectedUser
            ? [deletionPreview.selectedUser]
            : [deletionUser];

    const names = affectedUsers
        .map(user => `• ${getSummaryName(user)} (ID: ${user.id})`)
        .join('\n');

    const confirmationText = deletionMode === 'family'
        ? `Будут удалены все аккаунты из списка:\n\n${names}\n\nИстория попыток и прогресс этих пользователей также будут удалены. Продолжить?`
        : `Будет удалён аккаунт:\n\n${names}\n\nИстория попыток и прогресс этого пользователя также будут удалены. Остальные члены семьи останутся в системе. Продолжить?`;

    if (!window.confirm(confirmationText)) return;

    setSaving(true);
    setMessage('');

    try {
        await apiRequest(
            `${API_URL}/admin/users/${deletionUser.id}?mode=${deletionMode}`,
            { method: 'DELETE' }
        );

        setDeletionUser(null);
        setDeletionPreview(null);
        setDeletionMode('single');
        setMessage(
            deletionMode === 'family'
                ? 'Связанные аккаунты семьи удалены.'
                : 'Аккаунт удалён. Остальные члены семьи сохранены.'
        );

        await loadUsers();
    } catch (error) {
        setMessage(`Не удалось удалить пользователя: ${error.message}`);
    } finally {
        setSaving(false);
    }
};

// Меняю пароль существующего пользователя.
const handlePasswordChange = async () => {
    if (!editingUserId) return;

    const password = window.prompt(
        'Введите новый пароль. Минимальная длина — 8 символов.'
    );

    if (password === null) return;

    if (password.length < 8) {
        setMessage('Пароль должен содержать не менее 8 символов.');
        return;
    }

    setSaving(true);
    setMessage('');

    try {
        await apiRequest(`${API_URL}/admin/users/${editingUserId}/password`, {
            method: 'PUT',
            body: JSON.stringify({ password })
        });

        setMessage('Пароль пользователя изменён.');
    } catch (error) {
        setMessage(`Не удалось изменить пароль: ${error.message}`);
    } finally {
        setSaving(false);
    }
};

// Показываю родителя и всех привязанных детей в одной ячейке.
const renderRelation = user => {
    if (user.parentId) {
        const parent = users.find(item => item.id === user.parentId);

        return (
            <>
                    <span>
                        Родитель: {parent ? getUserFullName(parent) : `ID ${user.parentId}`}
                    </span>
                <span className="admin-user-relation-secondary">
                        ID родителя: {user.parentId}
                    </span>
            </>
        );
    }

    if (user.role === 'PARENT') {
        const children = user.children || [];

        if (children.length === 0) {
            return <span>Дети не указаны</span>;
        }

        return (
            <>
                <span>Детей: {children.length}</span>
                {children.map(child => (
                    <span className="admin-user-relation-secondary" key={child.id}>
                            {getSummaryName(child)} (ID: {child.id})
                        </span>
                ))}
            </>
        );
    }

    return <span>—</span>;
};

const affectedUsers = deletionMode === 'family'
    ? deletionPreview?.affectedUsers || []
    : deletionPreview?.selectedUser
        ? [deletionPreview.selectedUser]
        : deletionUser
            ? [deletionUser]
            : [];

const isAdmin = currentUserRole === 'ADMIN';
const canCreateUsers = isAdmin
    || currentUserPermissions.includes('MANAGE_USERS')
    || currentUserPermissions.includes('MANAGE_STAFF');
const canManageLearning = isAdmin
    || currentUserPermissions.includes('MANAGE_COURSE_ACCESS')
    || currentUserPermissions.includes('MANAGE_SCHEDULES');

const canManageUserAccount = user => {
    if (isAdmin) return true;
    const staffRole = ['TEACHER', 'MANAGER', 'LEADERSHIP'].includes(user.role);
    return staffRole
        ? currentUserPermissions.includes('MANAGE_STAFF')
        : currentUserPermissions.includes('MANAGE_USERS');
};

// Показываю отдельный экран обучения, не затрагивая форму пользователя.
if (learningUser) {
    return (
        <AdminUserLearning
            user={learningUser}
            onBack={returnFromLearning}
            currentUserRole={currentUserRole}
            currentUserPermissions={currentUserPermissions}
        />
    );
}

return (
    <section className="admin-panel admin-users">
        {message && (
            <div className="admin-message" role="status">
                {message}
            </div>
        )}

        {screen === 'list' ? (
            <>
                <div className="admin-users-toolbar">
                    <div>
                        <h2>Пользователи</h2>
                        <p className="admin-users-count">
                            Всего пользователей: {users.length}
                        </p>
                    </div>

                    {canCreateUsers && (
                        <button
                            type="button"
                            className="admin-primary-button"
                            onClick={openCreateForm}
                        >
                            + Добавить пользователя
                        </button>
                    )}
                </div>

                <label className="admin-field admin-search">
                    Поиск пользователя
                    <input
                        type="search"
                        value={search}
                        onChange={event => setSearch(event.target.value)}
                        placeholder="ФИО, email, телефон, Telegram или роль..."
                    />
                </label>

                {loading ? (
                    <p className="admin-loading">Загружаю пользователей...</p>
                ) : filteredUsers.length === 0 ? (
                    <div className="admin-users-empty">
                        <strong>Пользователи не найдены</strong>
                        <p>Измени запрос или создай нового пользователя.</p>
                    </div>
                ) : (
                    <div className="admin-table-wrapper">
                        <table className="admin-table admin-users-table">
                            <thead>
                            <tr>
                                <th>ID</th>
                                <th>Фамилия</th>
                                <th>Имя</th>
                                <th>Отчество</th>
                                <th>Контакты</th>
                                <th>Роль</th>
                                <th>Связь</th>
                                <th>Действия</th>
                            </tr>
                            </thead>

                            <tbody>
                            {filteredUsers.map(user => {
                                const name = splitFullName(user);

                                return (
                                    <tr key={user.id}>
                                        <td>
                                                <span className="admin-user-id">
                                                    {user.id}
                                                </span>
                                        </td>

                                        <td>{name.lastName || '—'}</td>
                                        <td>{name.firstName || '—'}</td>
                                        <td>{name.patronymic || '—'}</td>

                                        <td className="admin-user-contacts">
                                                <span className="admin-user-email">
                                                    {user.email || 'Email не указан'}
                                                </span>

                                            {user.phone && <span>☎ {user.phone}</span>}

                                            {user.telegramUsername && (
                                                <span>
                                                        ✈ @{user.telegramUsername.replace(/^@/, '')}
                                                    </span>
                                            )}
                                        </td>

                                        <td>
                                                <span className={`admin-user-role role-${(user.role || '').toLowerCase()}`}>
                                                    {ROLE_LABELS[user.role] || user.role || '—'}
                                                </span>
                                        </td>

                                        <td className="admin-user-relation">
                                            {renderRelation(user)}
                                        </td>

                                        <td>
                                            <div className="admin-user-actions">
                                                {canManageLearning && (
                                                    <button
                                                        type="button"
                                                        className="admin-user-open"
                                                        onClick={() => openLearningScreen(user)}
                                                    >
                                                        Обучение
                                                    </button>
                                                )}
                                                {canManageUserAccount(user) && (
                                                    <>
                                                        <button
                                                            type="button"
                                                            className="admin-user-edit"
                                                            onClick={() => openEditForm(user)}
                                                            aria-label={`Редактировать пользователя ${getUserFullName(user)}`}
                                                            title="Редактировать"
                                                        >
                                                            ✎ Редактировать
                                                        </button>
                                                        <button
                                                            type="button"
                                                            className="admin-user-delete"
                                                            disabled={saving}
                                                            onClick={() => openDeletionDialog(user)}
                                                        >
                                                            Удалить
                                                        </button>
                                                    </>
                                                )}
                                            </div>
                                        </td>
                                    </tr>
                                );
                            })}
                            </tbody>
                        </table>
                    </div>
                )}
            </>
        ) : (
            <>
                <div className="admin-users-toolbar">
                    <div>
                        <h2>
                            {editingUserId
                                ? `Пользователь №${editingUserId}`
                                : 'Новый пользователь'}
                        </h2>
                        <p className="admin-users-count">
                            {editingUserId
                                ? 'Изменение данных пользователя'
                                : 'Создание учётной записи'}
                        </p>
                    </div>
                </div>

                <form onSubmit={handleSave} className="admin-user-form">
                    <div className="admin-user-form-grid">
                        <label className="admin-field">
                            Фамилия
                            <input
                                value={form.lastName}
                                onChange={event => updateField('lastName', event.target.value)}
                                autoComplete="family-name"
                                required
                            />
                        </label>

                        <label className="admin-field">
                            Имя
                            <input
                                value={form.firstName}
                                onChange={event => updateField('firstName', event.target.value)}
                                autoComplete="given-name"
                                required
                            />
                        </label>

                        <label className="admin-field">
                            Отчество
                            <input
                                value={form.patronymic}
                                onChange={event => updateField('patronymic', event.target.value)}
                                autoComplete="additional-name"
                            />
                        </label>

                        <label className="admin-field">
                            Email
                            <input
                                type="email"
                                value={form.email}
                                onChange={event => updateField('email', event.target.value)}
                                autoComplete="email"
                                required
                            />
                        </label>

                        {!editingUserId && (
                            <label className="admin-field">
                                Пароль
                                <input
                                    type="password"
                                    value={form.password}
                                    onChange={event => updateField('password', event.target.value)}
                                    autoComplete="new-password"
                                    minLength={8}
                                    required
                                />
                                <span className="admin-hint">Не менее 8 символов.</span>
                            </label>
                        )}

                        <label className="admin-field">
                            Телефон
                            <input
                                type="tel"
                                value={form.phone}
                                onChange={event => updateField('phone', event.target.value)}
                                placeholder="+7..."
                                autoComplete="tel"
                            />
                        </label>

                        <label className="admin-field">
                            Ник Telegram
                            <input
                                value={form.telegramUsername}
                                onChange={event => updateField('telegramUsername', event.target.value)}
                                placeholder="@username"
                            />
                        </label>

                        <label className="admin-field">
                            Роль
                            <select
                                value={form.role}
                                onChange={event => updateField('role', event.target.value)}
                                required
                            >
                                {Object.entries(ROLE_LABELS).map(([value, label]) => (
                                    <option key={value} value={value}>
                                        {label}
                                    </option>
                                ))}
                            </select>
                        </label>

                        {['STUDENT', 'ADULT_STUDENT'].includes(form.role) && (
                            <label className="admin-field">
                                Родитель
                                <select
                                    value={form.parentId}
                                    onChange={event => updateField('parentId', event.target.value)}
                                >
                                    <option value="">Без родителя</option>
                                    {users
                                        .filter(user =>
                                            user.role === 'PARENT' &&
                                            String(user.id) !== String(editingUserId)
                                        )
                                        .map(parent => (
                                            <option key={parent.id} value={parent.id}>
                                                {getUserFullName(parent) || parent.email} (ID: {parent.id})
                                            </option>
                                        ))}
                                </select>
                            </label>
                        )}
                    </div>

                    {form.role === 'PARENT' && (
                        <section className="admin-permissions-section">
                            <h3>Дети</h3>
                            <p className="admin-hint">
                                Можно добавить любое количество детей.
                            </p>

                            {form.childIds.length === 0 ? (
                                <p className="admin-hint">Дети не добавлены.</p>
                            ) : (
                                <ul className="admin-children-list">
                                    {form.childIds.map(childId => {
                                        const child = users.find(item => item.id === childId);

                                        return (
                                            <li key={childId}>
                                                <span>
                                                    {child
                                                        ? `${getUserFullName(child) || child.email} (ID: ${child.id})`
                                                        : `Пользователь №${childId}`}
                                                </span>
                                                <button
                                                    type="button"
                                                    className="admin-secondary-button"
                                                    onClick={() => removeChild(childId)}
                                                >
                                                    Убрать
                                                </button>
                                            </li>
                                        );
                                    })}
                                </ul>
                            )}

                            <label className="admin-field">
                                Добавить ребёнка
                                <select
                                    value=""
                                    onChange={event => addChild(event.target.value)}
                                >
                                    <option value="">Выберите ученика</option>
                                    {users
                                        .filter(user =>
                                            ['STUDENT', 'ADULT_STUDENT'].includes(user.role) &&
                                            !form.childIds.includes(user.id)
                                        )
                                        .map(student => (
                                            <option key={student.id} value={student.id}>
                                                {getUserFullName(student) || student.email} (ID: {student.id})
                                                {student.parentId ? ' — уже привязан к другому родителю' : ''}
                                            </option>
                                        ))}
                                </select>
                            </label>
                        </section>
                    )}

                    {currentUserRole === 'ADMIN' && ['TEACHER', 'MANAGER', 'LEADERSHIP'].includes(form.role) && (
                        <section className="admin-permissions-section">
                            <h3>Доступ к разделам админки</h3>
                            <p className="admin-hint">
                                Отметьте разделы, к которым сотрудник получит полный доступ. Без отметки раздел останется закрыт.
                            </p>

                            <div className="admin-permissions-grid">
                                {PERMISSION_OPTIONS.map(permission => (
                                    <label
                                        className="admin-user-checkbox"
                                        key={permission.value}
                                    >
                                        <input
                                            type="checkbox"
                                            checked={form.adminPermissions.includes(permission.value)}
                                            onChange={event =>
                                                togglePermission(
                                                    permission.value,
                                                    event.target.checked
                                                )
                                            }
                                        />
                                        <span>{permission.label}</span>
                                    </label>
                                ))}
                            </div>
                        </section>
                    )}

                    {form.role === 'ADMIN' && (
                        <p className="admin-hint">
                            Администратор имеет полный доступ к системе.
                        </p>
                    )}

                    <div className="admin-form-actions">
                        {editingUserId && canManageLearning && (
                            <button
                                type="button"
                                className="admin-secondary-button"
                                disabled={saving}
                                onClick={() => {
                                    const selectedUser = users.find(
                                        user => user.id === editingUserId
                                    );

                                    if (selectedUser) {
                                        openLearningScreen(selectedUser);
                                    }
                                }}
                            >
                                Управление обучением
                            </button>
                        )}

                        <button
                            type="submit"
                            className="admin-primary-button"
                            disabled={saving}
                        >
                            {saving
                                ? 'Сохраняю...'
                                : editingUserId
                                    ? 'Сохранить изменения'
                                    : 'Создать пользователя'}
                        </button>

                        {editingUserId && (
                            <button
                                type="button"
                                className="admin-secondary-button"
                                disabled={saving}
                                onClick={handlePasswordChange}
                            >
                                Изменить пароль
                            </button>
                        )}

                        <button
                            type="button"
                            className="admin-secondary-button"
                            disabled={saving}
                            onClick={returnToList}
                        >
                            Назад к списку
                        </button>
                    </div>
                </form>
            </>
        )}

        {deletionUser && (
            <div
                className="admin-delete-overlay"
                role="presentation"
                onMouseDown={event => {
                    if (event.target === event.currentTarget) {
                        closeDeletionDialog();
                    }
                }}
            >
                <section
                    className="admin-delete-dialog"
                    role="dialog"
                    aria-modal="true"
                    aria-labelledby="admin-delete-title"
                >
                    <h2 id="admin-delete-title">Удаление аккаунта</h2>

                    <p>
                        Выбери, что именно нужно удалить. Перед подтверждением
                        проверь список затрагиваемых аккаунтов.
                    </p>

                    {deletionLoading ? (
                        <p className="admin-loading">
                            Проверяю семейные связи...
                        </p>
                    ) : (
                        <>
                            <label className="admin-delete-option">
                                <input
                                    type="radio"
                                    name="deletionMode"
                                    value="single"
                                    checked={deletionMode === 'single'}
                                    onChange={() => setDeletionMode('single')}
                                    disabled={saving}
                                />
                                <span>
                                        <strong>Удалить только этот аккаунт</strong>
                                        <span>
                                            Остальные члены семьи останутся в системе.
                                            Если это родитель, дети будут отвязаны от него.
                                        </span>
                                    </span>
                            </label>

                            <label className="admin-delete-option">
                                <input
                                    type="radio"
                                    name="deletionMode"
                                    value="family"
                                    checked={deletionMode === 'family'}
                                    onChange={() => setDeletionMode('family')}
                                    disabled={saving}
                                />
                                <span>
                                        <strong>Удалить всю семью</strong>
                                        <span>
                                            Будут удалены выбранный пользователь,
                                            его родитель (если есть) и все дети этого родителя.
                                        </span>
                                    </span>
                            </label>

                            <div className="admin-delete-affected">
                                <strong>Аккаунты, которые будут удалены:</strong>

                                {affectedUsers.length === 0 ? (
                                    <p>Список пока недоступен.</p>
                                ) : (
                                    <ul>
                                        {affectedUsers.map(user => (
                                            <li key={user.id}>
                                                <strong>{getSummaryName(user)}</strong>
                                                <span>
                                                        {ROLE_LABELS[user.role] || user.role}
                                                    {' · '}ID: {user.id}
                                                    {user.email ? ` · ${user.email}` : ''}
                                                    </span>
                                            </li>
                                        ))}
                                    </ul>
                                )}

                                <p className="admin-delete-warning">
                                    История попыток и прогресс удаляемых аккаунтов
                                    также будут удалены. Сами уроки и задания сохранятся.
                                </p>
                            </div>
                        </>
                    )}

                    <div className="admin-form-actions">
                        <button
                            type="button"
                            className="admin-user-delete"
                            onClick={confirmDelete}
                            disabled={saving || deletionLoading || affectedUsers.length === 0}
                        >
                            {saving ? 'Удаляю...' : 'Подтвердить удаление'}
                        </button>

                        <button
                            type="button"
                            className="admin-secondary-button"
                            onClick={closeDeletionDialog}
                            disabled={saving}
                        >
                            Отмена
                        </button>
                    </div>
                </section>
            </div>
        )}
    </section>
);
}

export default AdminUsers;
