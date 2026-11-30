import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import './CrmPage.css';
import { API_URL } from './config.js';


const DEAL_STAGES = [
    { value: 'NEW', label: 'Новые лиды' },
    { value: 'IGNORED', label: 'Игнор' },
    { value: 'CONTACTED', label: 'Контакт состоялся' },
    { value: 'WAITING_PAYMENT', label: 'Ждём оплату' },
    { value: 'SUCCESS', label: 'Успешно реализовано' },
    { value: 'CLOSED', label: 'Закрыто нереализовано' },
];

const STUDENT_STAGES = [
    { value: 'ACTIVE', label: 'Активные' },
    { value: 'CLOSING_SOON', label: 'Скоро закрывается' },
    { value: 'ACCESS_CLOSED', label: 'Доступ закрылся' },
    { value: 'UPSELL', label: 'Апсейл' },
    { value: 'GRADUATES', label: 'Выпускники' },
];

const TASK_STATUSES = [
    { value: 'IN_PROGRESS', label: 'В работе' },
    { value: 'COMPLETED', label: 'Выполнена' },
    { value: 'CANCELLED', label: 'Отменена' },
];

const EMPTY_DEAL = {
    clientName: '',
    phone: '',
    email: '',
    courseId: '',
    courseSearch: '',
    amount: '',
    comment: '',
    stage: 'NEW',
    responsibleId: '',
    responsibleSearch: '',
};

const EMPTY_TASK = {
    title: '',
    description: '',
    clientName: '',
    dealId: '',
    managerEmail: '',
    responsibleSearch: '',
    dueAt: '',
};

const EMPTY_FILTERS = {
    responsibleIds: [],
    courseIds: [],
    createdFrom: '',
    createdTo: '',
    closedFrom: '',
    closedTo: '',
    taskManagerEmail: '',
    studentExpiryFrom: '',
    studentExpiryTo: '',
};

function readToken() {
    return localStorage.getItem('edupath_token');
}

// Получаю устойчивый ключ пользователя, чтобы фильтры были персональными.
function getUserKey() {
    const token = readToken();

    if (!token) return 'anonymous';

    try {
        const payload = token.split('.')[1];
        const decoded = JSON.parse(
            window.atob(payload.replace(/-/g, '+').replace(/_/g, '/')),
        );

        return String(decoded.email || decoded.sub || decoded.username || 'crm-user')
            .toLocaleLowerCase('ru-RU');
    } catch {
        return token.slice(-24);
    }
}

function readSavedJson(key, fallback) {
    try {
        const value = localStorage.getItem(key);
        return value ? JSON.parse(value) : fallback;
    } catch {
        return fallback;
    }
}

async function apiRequest(url, options = {}) {
    const token = readToken();
    const isFormData = options.body instanceof FormData;

    const response = await fetch(url, {
        ...options,
        headers: {
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
            ...(!isFormData ? { 'Content-Type': 'application/json' } : {}),
            ...options.headers,
        },
    });

    if (response.status === 401 || response.status === 403) {
        throw new Error(
            response.status === 401
                ? 'Сессия завершена. Войдите в аккаунт заново.'
                : 'Для работы с CRM нужны права администратора.',
        );
    }

    if (!response.ok) {
        const errorText = await response.text();
        throw new Error(errorText || `Ошибка сервера: ${response.status}`);
    }

    if (response.status === 204) return null;

    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

function formatMoney(amount) {
    if (amount === null || amount === undefined || amount === '') {
        return 'Сумма не указана';
    }

    return `${Number(amount).toLocaleString('ru-RU', {
        maximumFractionDigits: 2,
    })} ₽`;
}

function formatDate(value) {
    if (!value) return 'Без срока';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return 'Без срока';

    return date.toLocaleString('ru-RU', {
        day: '2-digit',
        month: 'short',
        hour: '2-digit',
        minute: '2-digit',
    });
}

function datePart(value) {
    if (!value) return '';
    return String(value).slice(0, 10);
}

function isTaskDone(task) {
    return task.status === 'COMPLETED' || task.status === 'DONE';
}

function isOverdue(task) {
    if (!task.dueAt || isTaskDone(task) || task.status === 'CANCELLED') {
        return false;
    }

    return new Date(task.dueAt).getTime() < Date.now();
}

function sortTasks(tasks) {
    return [...tasks].sort((a, b) => {
        const aDone = isTaskDone(a) || a.status === 'CANCELLED';
        const bDone = isTaskDone(b) || b.status === 'CANCELLED';

        if (aDone !== bDone) return aDone ? 1 : -1;

        const aTime = a.dueAt ? new Date(a.dueAt).getTime() : Number.MAX_SAFE_INTEGER;
        const bTime = b.dueAt ? new Date(b.dueAt).getTime() : Number.MAX_SAFE_INTEGER;

        return aTime - bTime;
    });
}

function CrmPage() {
    const navigate = useNavigate();
    const userKey = getUserKey();

    const filterStorageKey = `edupath_crm_filters_${userKey}`;
    const presetStorageKey = `edupath_crm_filter_presets_${userKey}`;

    const [activeSection, setActiveSection] = useState('deals');
    const [deals, setDeals] = useState([]);
    const [tasks, setTasks] = useState([]);
    const [students, setStudents] = useState([]);
    const [courses, setCourses] = useState([]);
    const [managers, setManagers] = useState([]);

    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(true);
    const [hasCrmAccess, setHasCrmAccess] = useState(null);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');

    const [dealDialog, setDealDialog] = useState(false);
    const [taskDialog, setTaskDialog] = useState(false);
    const [editingDealId, setEditingDealId] = useState(null);
    const [dealForm, setDealForm] = useState(EMPTY_DEAL);
    const [taskForm, setTaskForm] = useState(EMPTY_TASK);
    const [selectedDeal, setSelectedDeal] = useState(null);

    const [taskFilter, setTaskFilter] = useState('ALL');
    const [showDealFilters, setShowDealFilters] = useState(false);
    const [filters, setFilters] = useState(
        () => readSavedJson(filterStorageKey, EMPTY_FILTERS),
    );
    const [filterPresets, setFilterPresets] = useState(
        () => readSavedJson(presetStorageKey, []),
    );
    const [selectedPreset, setSelectedPreset] = useState('');

    const [showAllCourses, setShowAllCourses] = useState(false);
    const [showAllDealManagers, setShowAllDealManagers] = useState(false);
    const [showAllTaskManagers, setShowAllTaskManagers] = useState(false);

    // Сохраняю фильтры и наборы фильтров отдельно для каждого пользователя.
    useEffect(() => {
        localStorage.setItem(filterStorageKey, JSON.stringify(filters));
    }, [filters, filterStorageKey]);

    useEffect(() => {
        localStorage.setItem(presetStorageKey, JSON.stringify(filterPresets));
    }, [filterPresets, presetStorageKey]);

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');

        try {
            const [dealData, taskData, optionData, studentData] = await Promise.all([
                apiRequest(`${API_URL}/deals`),
                apiRequest(`${API_URL}/tasks`),
                apiRequest(`${API_URL}/crm/options`),
                apiRequest(`${API_URL}/crm/students`),
            ]);

            setDeals(Array.isArray(dealData) ? dealData : []);
            setTasks(Array.isArray(taskData) ? taskData : []);
            setCourses(Array.isArray(optionData?.courses) ? optionData.courses : []);
            setManagers(Array.isArray(optionData?.managers) ? optionData.managers : []);
            setStudents(Array.isArray(studentData) ? studentData : []);
        } catch (requestError) {
            setError(requestError.message || 'Не удалось загрузить CRM.');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        const token = readToken();

        if (!token) {
            navigate('/login', { replace: true });
            return;
        }

        let active = true;

        const checkAccessAndLoad = async () => {
            setLoading(true);
            setError('');

            try {
                const response = await fetch(`${API_URL}/profile`, {
                    headers: { Authorization: `Bearer ${token}` },
                });

                if (!response.ok) {
                    if (response.status === 401) {
                        navigate('/login', { replace: true });
                        return;
                    }
                    throw new Error('Не удалось проверить права доступа.');
                }

                const profile = await response.json();
                const allowed = profile.role === 'ADMIN'
                    || (Array.isArray(profile.adminPermissions)
                        && profile.adminPermissions.includes('MANAGE_CRM'));

                if (!active) return;

                setHasCrmAccess(allowed);

                if (allowed) {
                    await loadData();
                } else {
                    setLoading(false);
                }
            } catch (requestError) {
                if (!active) return;
                setHasCrmAccess(false);
                setError(requestError.message || 'Не удалось проверить права доступа.');
                setLoading(false);
            }
        };

        checkAccessAndLoad();

        return () => {
            active = false;
        };
    }, [loadData, navigate]);

    const stats = useMemo(() => ({
        total: deals.length,
        newLeads: deals.filter(deal => deal.stage === 'NEW').length,
        waiting: deals.filter(deal => deal.stage === 'WAITING_PAYMENT').length,
        successful: deals.filter(deal => deal.stage === 'SUCCESS').length,
        totalAmount: deals.reduce((sum, deal) => sum + Number(deal.amount || 0), 0),
        openTasks: tasks.filter(task => !isTaskDone(task) && task.status !== 'CANCELLED').length,
        overdueTasks: tasks.filter(isOverdue).length,
    }), [deals, tasks]);

    const managerName = email => {
        const manager = managers.find(item =>
            String(item.email).toLocaleLowerCase('ru-RU') ===
            String(email || '').toLocaleLowerCase('ru-RU'),
        );

        return manager ? manager.fullName : email;
    };

    const filteredDeals = useMemo(() => {
        const query = search.trim().toLocaleLowerCase('ru-RU');

        return deals.filter(deal => {
            const matchesSearch = !query || [
                deal.clientName,
                deal.phone,
                deal.email,
                deal.contact,
                deal.courseName,
                deal.comment,
                deal.responsibleEmail,
                deal.id == null ? '' : String(deal.id),
            ].some(value => String(value || '').toLocaleLowerCase('ru-RU').includes(query));

            const matchesResponsible =
                filters.responsibleIds.length === 0 ||
                filters.responsibleIds.includes(String(deal.responsibleId || ''));

            const matchesCourse =
                filters.courseIds.length === 0 ||
                filters.courseIds.includes(String(deal.courseId || ''));

            const created = datePart(deal.createdAt);
            const closed = datePart(deal.closedAt);

            const matchesCreatedFrom = !filters.createdFrom || created >= filters.createdFrom;
            const matchesCreatedTo = !filters.createdTo || created <= filters.createdTo;
            const matchesClosedFrom = !filters.closedFrom || (closed && closed >= filters.closedFrom);
            const matchesClosedTo = !filters.closedTo || (closed && closed <= filters.closedTo);

            return matchesSearch
                && matchesResponsible
                && matchesCourse
                && matchesCreatedFrom
                && matchesCreatedTo
                && matchesClosedFrom
                && matchesClosedTo;
        });
    }, [deals, search, filters]);

    const sortedTasks = useMemo(() => sortTasks(tasks), [tasks]);

    const filteredTasks = useMemo(() => {
        const query = search.trim().toLocaleLowerCase('ru-RU');

        return sortedTasks.filter(task => {
            const matchesSearch = !query || [
                task.title,
                task.description,
                task.clientName,
                task.managerEmail,
                task.id == null ? '' : String(task.id),
            ].some(value => String(value || '').toLocaleLowerCase('ru-RU').includes(query));

            const matchesFilter =
                taskFilter === 'ALL'
                || (taskFilter === 'OPEN' && !isTaskDone(task) && task.status !== 'CANCELLED')
                || (taskFilter === 'OVERDUE' && isOverdue(task))
                || (taskFilter === 'DONE' && isTaskDone(task));

            const matchesManager = !filters.taskManagerEmail
                || String(task.managerEmail || '').toLocaleLowerCase('ru-RU')
                === filters.taskManagerEmail.toLocaleLowerCase('ru-RU');

            return matchesSearch && matchesFilter && matchesManager;
        });
    }, [sortedTasks, search, taskFilter, filters.taskManagerEmail]);

    const filteredStudents = useMemo(() => {
        const query = search.trim().toLocaleLowerCase('ru-RU');

        return students.filter(student => {
            const matchesSearch = !query || [
                student.studentName,
                student.studentEmail,
                student.courseTitle,
                student.stage,
                student.id == null ? '' : String(student.id),
            ].some(value => String(value || '').toLocaleLowerCase('ru-RU').includes(query));

            const expiry = datePart(student.accessUntil);
            const matchesExpiryFrom = !filters.studentExpiryFrom
                || (expiry && expiry >= filters.studentExpiryFrom);
            const matchesExpiryTo = !filters.studentExpiryTo
                || (expiry && expiry <= filters.studentExpiryTo);

            return matchesSearch && matchesExpiryFrom && matchesExpiryTo;
        });
    }, [students, search, filters.studentExpiryFrom, filters.studentExpiryTo]);

    const openCreateDeal = (stage = 'NEW') => {
        setEditingDealId(null);
        setDealForm({ ...EMPTY_DEAL, stage });
        setShowAllCourses(false);
        setShowAllDealManagers(false);
        setDealDialog(true);
        setError('');
        setNotice('');
    };

    const openEditDeal = deal => {
        const selectedCourse = courses.find(course =>
            String(course.id) === String(deal.courseId),
        );
        const selectedManager = managers.find(manager =>
            String(manager.id) === String(deal.responsibleId),
        );

        setEditingDealId(deal.id);
        setDealForm({
            clientName: deal.clientName || '',
            phone: deal.phone || '',
            email: deal.email || '',
            courseId: deal.courseId == null ? '' : String(deal.courseId),
            courseSearch: selectedCourse?.title || deal.courseName || '',
            amount: deal.amount == null ? '' : String(deal.amount),
            comment: deal.comment || '',
            stage: deal.stage || 'NEW',
            responsibleId: deal.responsibleId == null ? '' : String(deal.responsibleId),
            responsibleSearch: selectedManager
                ? `${selectedManager.fullName} (${selectedManager.email})`
                : deal.responsibleEmail || '',
        });

        setDealDialog(true);
        setSelectedDeal(null);
        setError('');
        setNotice('');
    };

    const selectCourse = course => {
        setDealForm(current => ({
            ...current,
            courseId: String(course.id),
            courseSearch: course.title,
            amount: course.price == null ? current.amount : String(course.price),
        }));
        setShowAllCourses(false);
    };

    const matchingCourses = courses.filter(course =>
        !dealForm.courseSearch.trim()
        || course.title.toLocaleLowerCase('ru-RU')
            .includes(dealForm.courseSearch.trim().toLocaleLowerCase('ru-RU')),
    );

    const matchingDealManagers = managers.filter(manager => {
        const query = dealForm.responsibleSearch.trim().toLocaleLowerCase('ru-RU');
        return !query
            || manager.fullName.toLocaleLowerCase('ru-RU').includes(query)
            || manager.email.toLocaleLowerCase('ru-RU').includes(query);
    });

    const matchingTaskManagers = managers.filter(manager => {
        const query = taskForm.responsibleSearch.trim().toLocaleLowerCase('ru-RU');
        return !query
            || manager.fullName.toLocaleLowerCase('ru-RU').includes(query)
            || manager.email.toLocaleLowerCase('ru-RU').includes(query);
    });

    const saveDeal = async event => {
        event.preventDefault();
        setError('');
        setNotice('');

        if (!dealForm.clientName.trim()) {
            setError('Укажи имя клиента.');
            return;
        }

        if (!dealForm.responsibleId) {
            setError('Назначь ответственного из списка сотрудников.');
            return;
        }

        if (!dealForm.courseId && dealForm.courseSearch.trim()) {
            setError('Выбери курс из существующего каталога или очисти поле курса.');
            return;
        }

        if (
            dealForm.amount.trim() !== ''
            && (!Number.isFinite(Number(dealForm.amount)) || Number(dealForm.amount) < 0)
        ) {
            setError('Сумма должна быть неотрицательным числом.');
            return;
        }

        const body = {
            clientName: dealForm.clientName.trim(),
            phone: dealForm.phone.trim() || null,
            email: dealForm.email.trim() || null,
            courseId: dealForm.courseId ? Number(dealForm.courseId) : null,
            amount: dealForm.amount.trim() === '' ? null : Number(dealForm.amount),
            comment: dealForm.comment.trim() || null,
            stage: dealForm.stage,
            responsibleId: Number(dealForm.responsibleId),
        };

        setSaving(true);

        try {
            const url = editingDealId === null
                ? `${API_URL}/deals`
                : `${API_URL}/deals/${editingDealId}`;

            await apiRequest(url, {
                method: editingDealId === null ? 'POST' : 'PUT',
                body: JSON.stringify(body),
            });

            setDealDialog(false);
            setDealForm(EMPTY_DEAL);
            setEditingDealId(null);
            setNotice(editingDealId === null ? 'Сделка создана.' : 'Сделка обновлена.');
            await loadData();
        } catch (requestError) {
            setError(requestError.message || 'Не удалось сохранить сделку.');
        } finally {
            setSaving(false);
        }
    };

    const changeStage = async (deal, stage) => {
        if (deal.stage === stage) return;

        setError('');
        setNotice('');

        try {
            const updated = await apiRequest(`${API_URL}/deals/${deal.id}/stage`, {
                method: 'PUT',
                body: JSON.stringify({ stage }),
            });

            setDeals(current => current.map(item =>
                item.id === deal.id ? { ...item, ...(updated || {}), stage } : item,
            ));

            setSelectedDeal(current =>
                current?.id === deal.id ? { ...current, ...(updated || {}), stage } : current,
            );

            setNotice(`Этап сделки «${deal.clientName}» изменён.`);
        } catch (requestError) {
            setError(requestError.message || 'Не удалось изменить этап.');
            await loadData();
        }
    };

    const deleteDeal = async deal => {
        if (!window.confirm(`Удалить сделку «${deal.clientName}»?`)) return;

        setError('');
        setNotice('');

        try {
            await apiRequest(`${API_URL}/deals/${deal.id}`, { method: 'DELETE' });
            setDeals(current => current.filter(item => item.id !== deal.id));
            setSelectedDeal(null);
            setNotice('Сделка удалена.');
        } catch (requestError) {
            setError(requestError.message || 'Не удалось удалить сделку.');
        }
    };

    const saveTask = async event => {
        event.preventDefault();
        setError('');
        setNotice('');

        if (!taskForm.title.trim()) {
            setError('Укажи название задачи.');
            return;
        }

        if (!taskForm.managerEmail) {
            setError('Назначь ответственного из списка сотрудников.');
            return;
        }

        const body = {
            title: taskForm.title.trim(),
            description: taskForm.description.trim() || null,
            clientName: taskForm.clientName.trim() || null,
            dealId: taskForm.dealId ? Number(taskForm.dealId) : null,
            managerEmail: taskForm.managerEmail,
            dueAt: taskForm.dueAt
                ? new Date(taskForm.dueAt).toISOString().slice(0, 19)
                : null,
            status: 'IN_PROGRESS',
        };

        setSaving(true);

        try {
            await apiRequest(`${API_URL}/tasks`, {
                method: 'POST',
                body: JSON.stringify(body),
            });

            setTaskDialog(false);
            setTaskForm(EMPTY_TASK);
            setNotice('Задача создана и добавлена в «В работе».');
            setActiveSection('tasks');
            await loadData();
        } catch (requestError) {
            setError(requestError.message || 'Не удалось создать задачу.');
        } finally {
            setSaving(false);
        }
    };

    const changeTaskStatus = async (task, status) => {
        setError('');
        setNotice('');

        const normalizedStatus = status === 'DONE' ? 'COMPLETED' : status;

        try {
            const updated = await apiRequest(`${API_URL}/tasks/${task.id}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status: normalizedStatus }),
            });

            setTasks(current => current.map(item =>
                item.id === task.id
                    ? { ...item, ...(updated || {}), status: normalizedStatus }
                    : item,
            ));
            setNotice('Статус задачи обновлён.');
        } catch (requestError) {
            setError(requestError.message || 'Не удалось изменить задачу.');
            await loadData();
        }
    };

    const deleteTask = async task => {
        if (!window.confirm(`Удалить задачу «${task.title}»?`)) return;

        try {
            await apiRequest(`${API_URL}/tasks/${task.id}`, { method: 'DELETE' });
            setTasks(current => current.filter(item => item.id !== task.id));
            setNotice('Задача удалена.');
        } catch (requestError) {
            setError(requestError.message || 'Не удалось удалить задачу.');
        }
    };

    const changeStudentStage = async (student, stage) => {
        setError('');
        setNotice('');

        try {
            const updated = await apiRequest(`${API_URL}/crm/students/${student.id}/stage`, {
                method: 'PUT',
                body: JSON.stringify({ stage }),
            });

            setStudents(current => current.map(item =>
                item.id === student.id ? { ...item, ...(updated || {}), stage } : item,
            ));
            setNotice(`Этап ученика по курсу «${student.courseTitle}» обновлён.`);
        } catch (requestError) {
            setError(requestError.message || 'Не удалось изменить этап ученика.');
            await loadData();
        }
    };

    const saveFilterPreset = () => {
        const name = window.prompt('Название набора фильтров:');
        if (!name || !name.trim()) return;

        const preset = {
            id: `${Date.now()}`,
            name: name.trim(),
            filters: { ...filters },
        };

        setFilterPresets(current => [...current, preset]);
        setSelectedPreset(preset.id);
        setNotice(`Набор фильтров «${preset.name}» сохранён.`);
    };

    const applyFilterPreset = presetId => {
        setSelectedPreset(presetId);

        if (!presetId) return;

        const preset = filterPresets.find(item => item.id === presetId);
        if (preset) {
            setFilters({ ...EMPTY_FILTERS, ...preset.filters });
        }
    };

    const deleteFilterPreset = () => {
        if (!selectedPreset) return;

        setFilterPresets(current => current.filter(item => item.id !== selectedPreset));
        setSelectedPreset('');
    };


    const getStageDeals = stage => filteredDeals.filter(deal => deal.stage === stage.value);
    const getStageStudents = stage => filteredStudents.filter(student => student.stage === stage.value);

    if (hasCrmAccess === null || loading) {
        return <div className="crm-page"><p>Проверяю доступ к CRM…</p></div>;
    }

    if (!hasCrmAccess) {
        return (
            <div className="crm-page">
                <main style={{ padding: 32 }}>
                    <h2>Доступ к CRM закрыт</h2>
                    <p>{error || 'Для работы с CRM необходимо разрешение MANAGE_CRM.'}</p>
                    <button type="button" onClick={() => navigate('/admin')}>
                        Вернуться в панель управления
                    </button>
                </main>
            </div>
        );
    }

    return (
        <div className="crm-page">
            <aside className="crm-sidebar">
                <button
                    type="button"
                    className="crm-brand"
                    onClick={() => navigate('/admin')}
                    title="Вернуться в панель администратора"
                >
                    <span className="crm-brand-mark">П</span>
                    <span className="crm-brand-copy">
                        <strong>Путь знаний</strong>
                        <small>CRM-пространство</small>
                    </span>
                </button>

                <div className="crm-workspace-label">РАБОЧЕЕ ПРОСТРАНСТВО</div>

                <nav className="crm-navigation" aria-label="Разделы CRM">
                    <button
                        type="button"
                        className={activeSection === 'deals' ? 'active' : ''}
                        onClick={() => {
                            setActiveSection('deals');
                            setSearch('');
                        }}
                    >
                        <span className="crm-nav-icon">▦</span>
                        Сделки
                        <span className="crm-nav-count">{deals.length}</span>
                    </button>

                    <button
                        type="button"
                        className={activeSection === 'students' ? 'active' : ''}
                        onClick={() => {
                            setActiveSection('students');
                            setSearch('');
                        }}
                    >
                        <span className="crm-nav-icon">♙</span>
                        Ученики
                        <span className="crm-nav-count">{students.length}</span>
                    </button>

                    <button
                        type="button"
                        className={activeSection === 'tasks' ? 'active' : ''}
                        onClick={() => {
                            setActiveSection('tasks');
                            setSearch('');
                        }}
                    >
                        <span className="crm-nav-icon">✓</span>
                        Задачи
                        {stats.openTasks > 0 && (
                            <span className="crm-nav-count">{stats.openTasks}</span>
                        )}
                    </button>
                </nav>

                <div className="crm-sidebar-bottom">
                    <div className="crm-sidebar-note">
                        <span className="crm-note-dot" />
                        <span>
                            <strong>Данные проекта</strong>
                            <small>Синхронизация с EduPath</small>
                        </span>
                    </div>

                    <button
                        type="button"
                        className="crm-back-button"
                        onClick={() => navigate('/admin')}
                    >
                        ← Панель администратора
                    </button>
                </div>
            </aside>

            <main className="crm-main">
                <header className="crm-topbar">
                    <div className="crm-breadcrumb">
                        <span>Путь знаний</span>
                        <span className="crm-breadcrumb-separator">/</span>
                        <strong>
                            {activeSection === 'deals'
                                ? 'Сделки'
                                : activeSection === 'students'
                                    ? 'Ученики'
                                    : 'Задачи'}
                        </strong>
                    </div>

                    <div className="crm-topbar-actions">
                        <span className="crm-admin-pill">
                            <span className="crm-admin-avatar">А</span>
                            Администрирование
                        </span>
                        <button
                            type="button"
                            className="crm-icon-button"
                            title="Обновить данные"
                            onClick={loadData}
                        >
                            ↻
                        </button>
                    </div>
                </header>

                <div className="crm-content">
                    <section className="crm-page-heading">
                        <div>
                            <div className="crm-eyebrow">УПРАВЛЕНИЕ ПРОДАЖАМИ</div>
                            <h1>
                                {activeSection === 'deals'
                                    ? 'Сделки'
                                    : activeSection === 'students'
                                        ? 'Ученики'
                                        : 'Задачи'}
                            </h1>
                            <p>
                                {activeSection === 'deals'
                                    ? 'Воронка продаж и контроль ответственных.'
                                    : activeSection === 'students'
                                        ? 'Отдельная карточка на каждого ученика и каждый приобретённый курс.'
                                        : 'Планируй работу, контролируй сроки и не теряй важные действия.'}
                            </p>
                        </div>

                        {activeSection !== 'students' && (
                            <button
                                type="button"
                                className="crm-primary-button"
                                onClick={activeSection === 'deals'
                                    ? () => openCreateDeal()
                                    : () => {
                                        setTaskForm(EMPTY_TASK);
                                        setShowAllTaskManagers(false);
                                        setTaskDialog(true);
                                        setError('');
                                    }}
                            >
                                <span>＋</span>
                                {activeSection === 'deals' ? 'Новая сделка' : 'Новая задача'}
                            </button>
                        )}
                    </section>

                    {error && (
                        <div className="crm-alert crm-alert-error" role="alert">
                            <span>!</span>
                            <div>{error}</div>
                            <button type="button" onClick={() => setError('')} aria-label="Закрыть">×</button>
                        </div>
                    )}

                    {notice && (
                        <div className="crm-alert crm-alert-success" role="status">
                            <span>✓</span>
                            <div>{notice}</div>
                            <button type="button" onClick={() => setNotice('')} aria-label="Закрыть">×</button>
                        </div>
                    )}

                    {activeSection === 'deals' && (
                        <>
                            <section className="crm-stats-grid">
                                <article className="crm-stat-card">
                                    <span className="crm-stat-icon crm-stat-violet">▦</span>
                                    <div><span>Всего сделок</span><strong>{stats.total}</strong></div>
                                </article>
                                <article className="crm-stat-card">
                                    <span className="crm-stat-icon crm-stat-blue">✳</span>
                                    <div><span>Новые лиды</span><strong>{stats.newLeads}</strong></div>
                                </article>
                                <article className="crm-stat-card">
                                    <span className="crm-stat-icon crm-stat-amber">◷</span>
                                    <div><span>Ждут оплату</span><strong>{stats.waiting}</strong></div>
                                </article>
                                <article className="crm-stat-card">
                                    <span className="crm-stat-icon crm-stat-green">✓</span>
                                    <div><span>Успешные сделки</span><strong>{stats.successful}</strong></div>
                                </article>
                            </section>
                        </>
                    )}

                    <section className="crm-toolbar">
                        <label className="crm-search">
                            <span>⌕</span>
                            <input
                                type="search"
                                value={search}
                                onChange={event => setSearch(event.target.value)}
                                placeholder={activeSection === 'deals'
                                    ? 'Поиск по клиенту, контакту, курсу или номеру…'
                                    : activeSection === 'students'
                                        ? 'Поиск по ученику, email или курсу…'
                                        : 'Поиск по задаче, клиенту или ответственному…'}
                            />
                            {search && (
                                <button type="button" onClick={() => setSearch('')} aria-label="Очистить поиск">×</button>
                            )}
                        </label>

                        {activeSection === 'deals' ? (
                            <div className="crm-toolbar-meta">
                                <span className="crm-live-dot" />
                                {filteredDeals.length} сделок
                                <span className="crm-toolbar-divider" />
                                Сумма: <strong>{formatMoney(
                                filteredDeals.reduce((sum, deal) => sum + Number(deal.amount || 0), 0),
                            )}</strong>
                                <button
                                    type="button"
                                    className="crm-secondary-button"
                                    onClick={() => setShowDealFilters(value => !value)}
                                >
                                    {showDealFilters ? 'Скрыть фильтры' : 'Фильтры'}
                                </button>
                            </div>
                        ) : activeSection === 'students' ? (
                            <div className="crm-toolbar-meta">
                                <span className="crm-live-dot" />
                                {filteredStudents.length} карточек учеников
                            </div>
                        ) : (
                            <div className="crm-task-filters">
                                {[
                                    { value: 'ALL', label: 'Все' },
                                    { value: 'OPEN', label: 'Активные' },
                                    { value: 'OVERDUE', label: 'Просроченные' },
                                    { value: 'DONE', label: 'Выполненные' },
                                ].map(filter => (
                                    <button
                                        type="button"
                                        key={filter.value}
                                        className={taskFilter === filter.value ? 'active' : ''}
                                        onClick={() => setTaskFilter(filter.value)}
                                    >
                                        {filter.label}
                                    </button>
                                ))}
                            </div>
                        )}
                    </section>

                    {showDealFilters && activeSection === 'deals' && (
                        <section className="crm-form" style={{ marginBottom: 20 }}>
                            <div className="crm-dialog-header">
                                <h2>Фильтры сделок</h2>
                            </div>

                            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 16 }}>
                                <label>Ответственные (можно несколько)
                                    <select
                                        multiple
                                        size={4}
                                        value={filters.responsibleIds}
                                        onChange={event => setFilters(current => ({
                                            ...current,
                                            responsibleIds: Array.from(event.target.selectedOptions, option => option.value),
                                        }))}
                                    >
                                        {managers.map(manager => (
                                            <option key={manager.id} value={String(manager.id)}>
                                                {manager.fullName}
                                            </option>
                                        ))}
                                    </select>
                                </label>

                                <label>Курсы (можно несколько)
                                    <select
                                        multiple
                                        size={4}
                                        value={filters.courseIds}
                                        onChange={event => setFilters(current => ({
                                            ...current,
                                            courseIds: Array.from(event.target.selectedOptions, option => option.value),
                                        }))}
                                    >
                                        {courses.map(course => (
                                            <option key={course.id} value={String(course.id)}>
                                                {course.title}
                                            </option>
                                        ))}
                                    </select>
                                </label>

                                <label>Создана с
                                    <input type="date" value={filters.createdFrom} onChange={event => setFilters(current => ({ ...current, createdFrom: event.target.value }))} />
                                </label>
                                <label>Создана по
                                    <input type="date" value={filters.createdTo} onChange={event => setFilters(current => ({ ...current, createdTo: event.target.value }))} />
                                </label>
                                <label>Закрыта с
                                    <input type="date" value={filters.closedFrom} onChange={event => setFilters(current => ({ ...current, closedFrom: event.target.value }))} />
                                </label>
                                <label>Закрыта по
                                    <input type="date" value={filters.closedTo} onChange={event => setFilters(current => ({ ...current, closedTo: event.target.value }))} />
                                </label>
                            </div>

                            <div className="crm-form-actions">
                                <select value={selectedPreset} onChange={event => applyFilterPreset(event.target.value)}>
                                    <option value="">Сохранённые наборы фильтров</option>
                                    {filterPresets.map(preset => (
                                        <option key={preset.id} value={preset.id}>{preset.name}</option>
                                    ))}
                                </select>
                                <button type="button" className="crm-secondary-button" onClick={saveFilterPreset}>
                                    Сохранить набор
                                </button>
                                <button type="button" className="crm-danger-button" onClick={deleteFilterPreset} disabled={!selectedPreset}>
                                    Удалить набор
                                </button>
                            </div>
                        </section>
                    )}

                    {activeSection === 'tasks' && (
                        <section className="crm-toolbar">
                            <label>Ответственный
                                <select
                                    value={filters.taskManagerEmail}
                                    onChange={event => setFilters(current => ({
                                        ...current,
                                        taskManagerEmail: event.target.value,
                                    }))}
                                >
                                    <option value="">Все сотрудники</option>
                                    {managers.map(manager => (
                                        <option key={manager.id} value={manager.email}>
                                            {manager.fullName}
                                        </option>
                                    ))}
                                </select>
                            </label>
                        </section>
                    )}

                    {activeSection === 'students' && (
                        <section className="crm-toolbar">
                            <label>Доступ заканчивается с
                                <input
                                    type="date"
                                    value={filters.studentExpiryFrom}
                                    onChange={event => setFilters(current => ({
                                        ...current,
                                        studentExpiryFrom: event.target.value,
                                    }))}
                                />
                            </label>
                            <label>Доступ заканчивается по
                                <input
                                    type="date"
                                    value={filters.studentExpiryTo}
                                    onChange={event => setFilters(current => ({
                                        ...current,
                                        studentExpiryTo: event.target.value,
                                    }))}
                                />
                            </label>
                        </section>
                    )}

                    {loading ? (
                        <div className="crm-loading">
                            <span className="crm-spinner" />
                            <span>Загружаю данные CRM…</span>
                        </div>
                    ) : activeSection === 'deals' ? (
                        <section className="crm-board" aria-label="Воронка продаж">
                            {DEAL_STAGES.map(stage => {
                                const stageDeals = getStageDeals(stage);
                                const stageTotal = stageDeals.reduce(
                                    (sum, deal) => sum + Number(deal.amount || 0),
                                    0,
                                );

                                return (
                                    <div className="crm-stage-column" key={stage.value}>
                                        <div className="crm-stage-heading">
                                            <div className={`crm-stage-indicator crm-stage-${stage.value.toLowerCase()}`} />
                                            <h2>{stage.label}</h2>
                                            <span className="crm-stage-count">{stageDeals.length}</span>
                                        </div>
                                        <div className="crm-stage-total">{formatMoney(stageTotal)}</div>

                                        <div className="crm-stage-cards">
                                            {stageDeals.map(deal => (
                                                <article
                                                    className="crm-deal-card"
                                                    key={deal.id}
                                                    onClick={() => setSelectedDeal(deal)}
                                                >
                                                    <div className="crm-deal-card-top">
                                                        <span className="crm-deal-id">СДЕЛКА #{deal.id}</span>
                                                        <button
                                                            type="button"
                                                            className="crm-card-more"
                                                            title="Редактировать сделку"
                                                            onClick={event => {
                                                                event.stopPropagation();
                                                                openEditDeal(deal);
                                                            }}
                                                        >
                                                            ···
                                                        </button>
                                                    </div>

                                                    <h3>{deal.clientName}</h3>

                                                    {(deal.phone || deal.email || deal.contact) && (
                                                        <p className="crm-deal-contact">
                                                            {[deal.phone, deal.email, !deal.phone && !deal.email ? deal.contact : null]
                                                                .filter(Boolean)
                                                                .join(' · ')}
                                                        </p>
                                                    )}

                                                    {deal.courseName && (
                                                        <div className="crm-course-chip">{deal.courseName}</div>
                                                    )}

                                                    {deal.responsibleEmail && (
                                                        <p className="crm-deal-contact">
                                                            Ответственный: {managerName(deal.responsibleEmail)}
                                                        </p>
                                                    )}

                                                    <div className="crm-deal-card-footer">
                                                        <strong>{formatMoney(deal.amount)}</strong>
                                                        <span className="crm-deal-avatar">
                                                            {(deal.clientName || '?').trim().charAt(0).toUpperCase()}
                                                        </span>
                                                    </div>

                                                    <label className="crm-stage-select-label">
                                                        Этап
                                                        <select
                                                            value={deal.stage || 'NEW'}
                                                            onClick={event => event.stopPropagation()}
                                                            onChange={event => {
                                                                event.stopPropagation();
                                                                changeStage(deal, event.target.value);
                                                            }}
                                                        >
                                                            {DEAL_STAGES.map(option => (
                                                                <option key={option.value} value={option.value}>
                                                                    {option.label}
                                                                </option>
                                                            ))}
                                                        </select>
                                                    </label>
                                                </article>
                                            ))}

                                            {stageDeals.length === 0 && (
                                                <div className="crm-stage-empty">
                                                    <span>＋</span>
                                                    <p>{search ? 'Ничего не найдено' : 'Пока нет сделок'}</p>
                                                </div>
                                            )}
                                        </div>

                                        <button
                                            type="button"
                                            className="crm-add-to-stage"
                                            onClick={() => openCreateDeal(stage.value)}
                                        >
                                            ＋ Добавить сделку
                                        </button>
                                    </div>
                                );
                            })}
                        </section>
                    ) : activeSection === 'students' ? (
                        <section className="crm-board" aria-label="Воронка учеников">
                            {STUDENT_STAGES.map(stage => {
                                const stageStudents = getStageStudents(stage);

                                return (
                                    <div className="crm-stage-column" key={stage.value}>
                                        <div className="crm-stage-heading">
                                            <div className={`crm-stage-indicator crm-stage-${stage.value.toLowerCase()}`} />
                                            <h2>{stage.label}</h2>
                                            <span className="crm-stage-count">{stageStudents.length}</span>
                                        </div>

                                        <div className="crm-stage-cards">
                                            {stageStudents.map(student => (
                                                <article className="crm-deal-card" key={student.id}>
                                                    <div className="crm-deal-card-top">
                                                        <span className="crm-deal-id">УЧЕНИК #{student.studentId}</span>
                                                    </div>
                                                    <h3>{student.studentName}</h3>
                                                    {student.studentEmail && (
                                                        <p className="crm-deal-contact">{student.studentEmail}</p>
                                                    )}
                                                    <div className="crm-course-chip">{student.courseTitle}</div>
                                                    <p className="crm-deal-contact">
                                                        Доступ до: {student.accessUntil || 'Не указан'}
                                                    </p>
                                                    {!student.accessEnabled && (
                                                        <p className="crm-deal-contact">
                                                            Доступ отключён вручную
                                                        </p>
                                                    )}
                                                    <label className="crm-stage-select-label">
                                                        Этап
                                                        <select
                                                            value={student.stage}
                                                            onChange={event => changeStudentStage(student, event.target.value)}
                                                        >
                                                            {STUDENT_STAGES.map(option => (
                                                                <option key={option.value} value={option.value}>
                                                                    {option.label}
                                                                </option>
                                                            ))}
                                                        </select>
                                                    </label>
                                                </article>
                                            ))}

                                            {stageStudents.length === 0 && (
                                                <div className="crm-stage-empty">
                                                    <span>♙</span>
                                                    <p>{search ? 'Ничего не найдено' : 'Пока нет учеников'}</p>
                                                </div>
                                            )}
                                        </div>
                                    </div>
                                );
                            })}
                        </section>
                    ) : (
                        <section className="crm-tasks-panel">
                            <div className="crm-tasks-summary">
                                <div>
                                    <strong>{stats.openTasks}</strong>
                                    <span>активных задач</span>
                                </div>
                                <div>
                                    <strong className={stats.overdueTasks ? 'crm-overdue-number' : ''}>
                                        {stats.overdueTasks}
                                    </strong>
                                    <span>просрочено</span>
                                </div>
                                <div>
                                    <strong>{tasks.filter(isTaskDone).length}</strong>
                                    <span>выполнено</span>
                                </div>
                            </div>

                            {filteredTasks.length === 0 ? (
                                <div className="crm-empty-state">
                                    <span className="crm-empty-icon">✓</span>
                                    <h2>Задач пока нет</h2>
                                    <p>Создай задачу вручную или добавь её из карточки сделки.</p>
                                    <button
                                        type="button"
                                        className="crm-primary-button"
                                        onClick={() => {
                                            setTaskForm(EMPTY_TASK);
                                            setTaskDialog(true);
                                        }}
                                    >
                                        ＋ Создать задачу
                                    </button>
                                </div>
                            ) : (
                                <div className="crm-task-list">
                                    {filteredTasks.map(task => {
                                        const done = isTaskDone(task);

                                        return (
                                            <article
                                                className={`crm-task-row ${isOverdue(task) ? 'is-overdue' : ''} ${done ? 'is-completed' : ''}`}
                                                key={task.id}
                                            >
                                                <button
                                                    type="button"
                                                    className={`crm-task-check ${done ? 'checked' : ''}`}
                                                    title={done ? 'Вернуть в работу' : 'Завершить задачу'}
                                                    onClick={() => changeTaskStatus(
                                                        task,
                                                        done ? 'IN_PROGRESS' : 'COMPLETED',
                                                    )}
                                                >
                                                    {done ? '✓' : ''}
                                                </button>

                                                <div className="crm-task-copy">
                                                    <h3>{task.title}</h3>
                                                    {task.description && <p>{task.description}</p>}
                                                    <div className="crm-task-meta">
                                                        {task.clientName && <span>Клиент: {task.clientName}</span>}
                                                        {task.managerEmail && <span>Ответственный: {managerName(task.managerEmail)}</span>}
                                                        {task.dealId && <span>Сделка #{task.dealId}</span>}
                                                    </div>
                                                </div>

                                                <div className="crm-task-due">
                                                    <span className={isOverdue(task) ? 'crm-overdue-label' : ''}>
                                                        {isOverdue(task) ? 'Просрочено' : 'Срок'}
                                                    </span>
                                                    <strong>{formatDate(task.dueAt)}</strong>
                                                </div>

                                                <div className="crm-task-status">
                                                    <select
                                                        aria-label={`Статус задачи ${task.title}`}
                                                        value={done ? 'COMPLETED' : task.status || 'IN_PROGRESS'}
                                                        onChange={event => changeTaskStatus(task, event.target.value)}
                                                    >
                                                        {TASK_STATUSES.map(status => (
                                                            <option key={status.value} value={status.value}>
                                                                {status.label}
                                                            </option>
                                                        ))}
                                                    </select>
                                                </div>

                                                <button
                                                    type="button"
                                                    className="crm-task-delete"
                                                    title="Удалить задачу"
                                                    onClick={() => deleteTask(task)}
                                                >
                                                    ×
                                                </button>
                                            </article>
                                        );
                                    })}
                                </div>
                            )}
                        </section>
                    )}
                </div>
            </main>

            {selectedDeal && (
                <div className="crm-overlay" onMouseDown={() => setSelectedDeal(null)}>
                    <section
                        className="crm-detail-panel"
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="crm-deal-detail-title"
                        onMouseDown={event => event.stopPropagation()}
                    >
                        <div className="crm-detail-header">
                            <div>
                                <span className="crm-eyebrow">КАРТОЧКА СДЕЛКИ #{selectedDeal.id}</span>
                                <h2 id="crm-deal-detail-title">{selectedDeal.clientName}</h2>
                            </div>
                            <button type="button" className="crm-close-button" onClick={() => setSelectedDeal(null)}>×</button>
                        </div>

                        <div className="crm-detail-value">
                            <span>Бюджет сделки</span>
                            <strong>{formatMoney(selectedDeal.amount)}</strong>
                        </div>

                        <div className="crm-detail-fields">
                            <div><span>Телефон</span><strong>{selectedDeal.phone || 'Не указан'}</strong></div>
                            <div><span>Email</span><strong>{selectedDeal.email || 'Не указан'}</strong></div>
                            <div><span>Курс</span><strong>{selectedDeal.courseName || 'Не указан'}</strong></div>
                            <div><span>Ответственный</span><strong>{managerName(selectedDeal.responsibleEmail) || 'Не указан'}</strong></div>
                            <div>
                                <span>Этап</span>
                                <select
                                    value={selectedDeal.stage || 'NEW'}
                                    onChange={event => changeStage(selectedDeal, event.target.value)}
                                >
                                    {DEAL_STAGES.map(stage => (
                                        <option key={stage.value} value={stage.value}>{stage.label}</option>
                                    ))}
                                </select>
                            </div>
                            <div><span>Комментарий</span><strong>{selectedDeal.comment || 'Нет комментария'}</strong></div>
                        </div>

                        <div className="crm-detail-actions">
                            <button type="button" className="crm-secondary-button" onClick={() => openEditDeal(selectedDeal)}>
                                Редактировать
                            </button>
                            <button
                                type="button"
                                className="crm-primary-button"
                                onClick={() => {
                                    setTaskForm({
                                        ...EMPTY_TASK,
                                        clientName: selectedDeal.clientName,
                                        dealId: String(selectedDeal.id),
                                    });
                                    setSelectedDeal(null);
                                    setTaskDialog(true);
                                }}
                            >
                                ＋ Создать задачу
                            </button>
                            <button type="button" className="crm-danger-button" onClick={() => deleteDeal(selectedDeal)}>
                                Удалить сделку
                            </button>
                        </div>
                    </section>
                </div>
            )}

            {dealDialog && (
                <div className="crm-overlay" onMouseDown={() => !saving && setDealDialog(false)}>
                    <section className="crm-dialog" role="dialog" aria-modal="true" aria-labelledby="crm-deal-form-title" onMouseDown={event => event.stopPropagation()}>
                        <div className="crm-dialog-header">
                            <div>
                                <span className="crm-eyebrow">ВОРОНКА ПРОДАЖ</span>
                                <h2 id="crm-deal-form-title">{editingDealId === null ? 'Новая сделка' : 'Редактирование сделки'}</h2>
                            </div>
                            <button type="button" className="crm-close-button" onClick={() => setDealDialog(false)}>×</button>
                        </div>

                        <form onSubmit={saveDeal} className="crm-form">
                            <label>Имя клиента *
                                <input
                                    value={dealForm.clientName}
                                    onChange={event => setDealForm(current => ({ ...current, clientName: event.target.value }))}
                                    maxLength={150}
                                    required
                                    autoFocus
                                />
                            </label>

                            <label>Телефон
                                <input
                                    type="tel"
                                    value={dealForm.phone}
                                    onChange={event => setDealForm(current => ({ ...current, phone: event.target.value }))}
                                    maxLength={30}
                                />
                            </label>

                            <label>Email
                                <input
                                    type="email"
                                    value={dealForm.email}
                                    onChange={event => setDealForm(current => ({ ...current, email: event.target.value }))}
                                    maxLength={150}
                                />
                            </label>

                            <label>Интересующий курс
                                <input
                                    value={dealForm.courseSearch}
                                    onChange={event => {
                                        setDealForm(current => ({
                                            ...current,
                                            courseSearch: event.target.value,
                                            courseId: '',
                                        }));
                                        setShowAllCourses(false);
                                    }}
                                    maxLength={200}
                                    autoComplete="off"
                                    placeholder="Начни вводить название курса"
                                />
                            </label>

                            {(dealForm.courseSearch.trim() || showAllCourses) && (
                                <div className="crm-stage-cards" style={{ maxHeight: 190, overflowY: 'auto' }}>
                                    {(showAllCourses ? courses : matchingCourses).map(course => (
                                        <button
                                            type="button"
                                            key={course.id}
                                            className="crm-secondary-button"
                                            style={{ width: '100%', justifyContent: 'space-between', marginBottom: 5 }}
                                            onClick={() => selectCourse(course)}
                                        >
                                            <span>{course.title}</span>
                                            <strong>{course.price == null ? 'Цена не задана' : formatMoney(course.price)}</strong>
                                        </button>
                                    ))}
                                    {!showAllCourses && matchingCourses.length === 0 && (
                                        <p>Курс не найден в каталоге. Выбери другой курс или покажи полный список.</p>
                                    )}
                                </div>
                            )}

                            <button
                                type="button"
                                className="crm-secondary-button"
                                onClick={() => setShowAllCourses(value => !value)}
                            >
                                {showAllCourses ? 'Скрыть полный список курсов' : 'Показать полный список курсов'}
                            </button>

                            {dealForm.courseId && (
                                <p>Выбран курс: {courses.find(course => String(course.id) === dealForm.courseId)?.title || dealForm.courseSearch}</p>
                            )}

                            <label>Бюджет, ₽
                                <input
                                    type="number"
                                    min="0"
                                    step="0.01"
                                    value={dealForm.amount}
                                    onChange={event => setDealForm(current => ({ ...current, amount: event.target.value }))}
                                />
                            </label>

                            <label>Этап сделки *
                                <select
                                    value={dealForm.stage}
                                    onChange={event => setDealForm(current => ({ ...current, stage: event.target.value }))}
                                >
                                    {DEAL_STAGES.map(stage => (
                                        <option key={stage.value} value={stage.value}>{stage.label}</option>
                                    ))}
                                </select>
                            </label>

                            <label>Ответственный сотрудник *
                                <input
                                    value={dealForm.responsibleSearch}
                                    onChange={event => {
                                        setDealForm(current => ({
                                            ...current,
                                            responsibleSearch: event.target.value,
                                            responsibleId: '',
                                        }));
                                        setShowAllDealManagers(false);
                                    }}
                                    autoComplete="off"
                                    placeholder="Имя или email менеджера"
                                    required={!dealForm.responsibleId}
                                />
                            </label>

                            {(dealForm.responsibleSearch.trim() || showAllDealManagers) && (
                                <div className="crm-stage-cards" style={{ maxHeight: 190, overflowY: 'auto' }}>
                                    {(showAllDealManagers ? managers : matchingDealManagers).map(manager => (
                                        <button
                                            type="button"
                                            key={manager.id}
                                            className="crm-secondary-button"
                                            style={{ width: '100%', justifyContent: 'space-between', marginBottom: 5 }}
                                            onClick={() => {
                                                setDealForm(current => ({
                                                    ...current,
                                                    responsibleId: String(manager.id),
                                                    responsibleSearch: `${manager.fullName} (${manager.email})`,
                                                }));
                                                setShowAllDealManagers(false);
                                            }}
                                        >
                                            <span>{manager.fullName}</span>
                                            <small>{manager.email}</small>
                                        </button>
                                    ))}
                                    {!showAllDealManagers && matchingDealManagers.length === 0 && (
                                        <p>Сотрудник не найден. Проверь имя или покажи полный список.</p>
                                    )}
                                </div>
                            )}

                            <button
                                type="button"
                                className="crm-secondary-button"
                                onClick={() => setShowAllDealManagers(value => !value)}
                            >
                                {showAllDealManagers ? 'Скрыть полный список' : 'Показать всех ответственных'}
                            </button>

                            {dealForm.responsibleId && (
                                <p>
                                    Ответственный: {managers.find(item => String(item.id) === dealForm.responsibleId)?.fullName || dealForm.responsibleSearch}
                                </p>
                            )}

                            <label>Комментарий
                                <textarea
                                    value={dealForm.comment}
                                    onChange={event => setDealForm(current => ({ ...current, comment: event.target.value }))}
                                    maxLength={2000}
                                    rows={3}
                                />
                            </label>

                            <div className="crm-form-actions">
                                <button type="button" className="crm-secondary-button" onClick={() => setDealDialog(false)} disabled={saving}>Отмена</button>
                                <button type="submit" className="crm-primary-button" disabled={saving}>
                                    {saving ? 'Сохраняю…' : 'Сохранить сделку'}
                                </button>
                            </div>
                        </form>
                    </section>
                </div>
            )}

            {taskDialog && (
                <div className="crm-overlay" onMouseDown={() => !saving && setTaskDialog(false)}>
                    <section className="crm-dialog" role="dialog" aria-modal="true" aria-labelledby="crm-task-form-title" onMouseDown={event => event.stopPropagation()}>
                        <div className="crm-dialog-header">
                            <div>
                                <span className="crm-eyebrow">ПЛАНИРОВАНИЕ РАБОТЫ</span>
                                <h2 id="crm-task-form-title">Новая задача</h2>
                            </div>
                            <button type="button" className="crm-close-button" onClick={() => setTaskDialog(false)}>×</button>
                        </div>

                        <form onSubmit={saveTask} className="crm-form">
                            <label>Название задачи *
                                <input
                                    value={taskForm.title}
                                    onChange={event => setTaskForm(current => ({ ...current, title: event.target.value }))}
                                    maxLength={200}
                                    required
                                    autoFocus
                                />
                            </label>

                            <label>Описание
                                <textarea
                                    value={taskForm.description}
                                    onChange={event => setTaskForm(current => ({ ...current, description: event.target.value }))}
                                    maxLength={2000}
                                    rows={3}
                                />
                            </label>

                            <label>Клиент
                                <input
                                    value={taskForm.clientName}
                                    onChange={event => setTaskForm(current => ({ ...current, clientName: event.target.value }))}
                                    maxLength={150}
                                />
                            </label>

                            <label>Связанная сделка
                                <select
                                    value={taskForm.dealId}
                                    onChange={event => {
                                        const dealId = event.target.value;
                                        const deal = deals.find(item => String(item.id) === dealId);
                                        setTaskForm(current => ({
                                            ...current,
                                            dealId,
                                            clientName: current.clientName || deal?.clientName || '',
                                        }));
                                    }}
                                >
                                    <option value="">Не привязывать</option>
                                    {deals.map(deal => (
                                        <option key={deal.id} value={deal.id}>
                                            #{deal.id} — {deal.clientName}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <label>Ответственный сотрудник *
                                <input
                                    value={taskForm.responsibleSearch}
                                    onChange={event => {
                                        setTaskForm(current => ({
                                            ...current,
                                            responsibleSearch: event.target.value,
                                            managerEmail: '',
                                        }));
                                        setShowAllTaskManagers(false);
                                    }}
                                    autoComplete="off"
                                    placeholder="Имя или email менеджера"
                                    required={!taskForm.managerEmail}
                                />
                            </label>

                            {(taskForm.responsibleSearch.trim() || showAllTaskManagers) && (
                                <div className="crm-stage-cards" style={{ maxHeight: 190, overflowY: 'auto' }}>
                                    {(showAllTaskManagers ? managers : matchingTaskManagers).map(manager => (
                                        <button
                                            type="button"
                                            key={manager.id}
                                            className="crm-secondary-button"
                                            style={{ width: '100%', justifyContent: 'space-between', marginBottom: 5 }}
                                            onClick={() => {
                                                setTaskForm(current => ({
                                                    ...current,
                                                    managerEmail: manager.email,
                                                    responsibleSearch: `${manager.fullName} (${manager.email})`,
                                                }));
                                                setShowAllTaskManagers(false);
                                            }}
                                        >
                                            <span>{manager.fullName}</span>
                                            <small>{manager.email}</small>
                                        </button>
                                    ))}
                                    {!showAllTaskManagers && matchingTaskManagers.length === 0 && (
                                        <p>Сотрудник не найден. Проверь имя или покажи полный список.</p>
                                    )}
                                </div>
                            )}

                            <button
                                type="button"
                                className="crm-secondary-button"
                                onClick={() => setShowAllTaskManagers(value => !value)}
                            >
                                {showAllTaskManagers ? 'Скрыть полный список' : 'Показать всех ответственных'}
                            </button>

                            {taskForm.managerEmail && (
                                <p>Ответственный: {managerName(taskForm.managerEmail)}</p>
                            )}

                            <label>Срок выполнения
                                <input
                                    type="datetime-local"
                                    value={taskForm.dueAt}
                                    onChange={event => setTaskForm(current => ({ ...current, dueAt: event.target.value }))}
                                />
                            </label>

                            <p>После создания задача появится в статусе «В работе».</p>

                            <div className="crm-form-actions">
                                <button type="button" className="crm-secondary-button" onClick={() => setTaskDialog(false)} disabled={saving}>Отмена</button>
                                <button type="submit" className="crm-primary-button" disabled={saving}>
                                    {saving ? 'Сохраняю…' : 'Создать задачу'}
                                </button>
                            </div>
                        </form>
                    </section>
                </div>
            )}
        </div>
    );
}

export default CrmPage;