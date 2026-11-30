import { useEffect, useMemo, useState } from 'react';
import './AdminUserLearning.css';
import AdminUserGamification from './AdminUserGamification';
import { API_URL } from './config.js';


async function request(url, options = {}) {
    const token = localStorage.getItem('edupath_token');
    const headers = { ...options.headers };

    if (token) headers.Authorization = `Bearer ${token}`;
    if (options.body) headers['Content-Type'] = 'application/json';

    const response = await fetch(url, { ...options, headers });

    if (!response.ok) {
        const text = await response.text();
        let message = text;

        try {
            message = JSON.parse(text).message || text;
        } catch {
            // Сохраняю исходный текст ошибки сервера.
        }

        throw new Error(message || `Ошибка ${response.status}`);
    }

    if (response.status === 204) return null;

    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

function SearchPicker({
    label,
    value,
    selected,
    onSelect,
    searchUrl,
    placeholder,
    disabled = false,
    emptyLabel = 'Ничего не найдено',
    clearLabel = 'Сбросить выбор',
    required = false
}) {
    const [text, setText] = useState(selected?.title || '');
    const [results, setResults] = useState([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [open, setOpen] = useState(false);

    useEffect(() => {
        if (disabled || !open || !searchUrl || !text.trim()) {
            return undefined;
        }

        let active = true;

        const timer = window.setTimeout(async () => {
            setLoading(true);
            setError('');

            try {
                const url = `${searchUrl}?q=${encodeURIComponent(text.trim())}`;
                const data = await request(url);

                if (!active) return;

                const options = Array.isArray(data) ? data : [];

                if (options.length > 0) {
                    setResults(options);
                } else {
                    // Показываю весь список, если совпадений нет.
                    const allData = await request(`${searchUrl}?q=`);

                    if (active) {
                        setResults(Array.isArray(allData) ? allData : []);
                    }
                }
            } catch (requestError) {
                if (active) {
                    setResults([]);
                    setError(requestError.message || 'Не удалось выполнить поиск');
                }
            } finally {
                if (active) setLoading(false);
            }
        }, 180);

        return () => {
            active = false;
            window.clearTimeout(timer);
        };
    }, [text, searchUrl, open, disabled]);

    function changeText(nextText) {
        setText(nextText);
        setOpen(Boolean(nextText.trim()));
        setError('');

        if (!nextText.trim()) {
            setResults([]);
            setLoading(false);
        }

        if (selected && nextText !== selected.title) {
            onSelect(null);
        }
    }

    function choose(item) {
        onSelect(item);
        setText(item.title || '');
        setResults([]);
        setOpen(false);
        setError('');
    }

    function clearSelection() {
        onSelect(null);
        setText('');
        setResults([]);
        setOpen(false);
        setError('');
    }

    return (
        <div className="learning-search-picker">
            <label>
                {label}
                <input
                    type="text"
                    value={text}
                    disabled={disabled}
                    required={required && !value}
                    autoComplete="off"
                    placeholder={placeholder}
                    onFocus={() => {
                        if (!disabled && text.trim()) setOpen(true);
                    }}
                    onChange={event => changeText(event.target.value)}
                    onKeyDown={event => {
                        if (event.key === 'Escape') setOpen(false);

                        if (event.key === 'Enter' && open && results.length > 0) {
                            event.preventDefault();
                            choose(results[0]);
                        }
                    }}
                />
            </label>

            {value && !disabled && (
                <button
                    type="button"
                    className="learning-search-clear"
                    onClick={clearSelection}
                >
                    {clearLabel}
                </button>
            )}

            {open && !disabled && text.trim() && (
                <div className="learning-search-results">
                    {loading && (
                        <div className="learning-search-status">
                            Ищу варианты...
                        </div>
                    )}

                    {error && (
                        <div className="learning-search-status learning-search-error">
                            {error}
                        </div>
                    )}

                    {!loading && !error && results.length === 0 && (
                        <div className="learning-search-status">
                            <strong>{emptyLabel}</strong>
                        </div>
                    )}

                    {!loading && !error && results.map(item => (
                        <button
                            type="button"
                            key={item.id}
                            className="learning-search-result"
                            onMouseDown={event => event.preventDefault()}
                            onClick={() => choose(item)}
                        >
                            <strong>{item.title}</strong>

                            {item.orderNumber != null && (
                                <span>№ {item.orderNumber}</span>
                            )}

                            {item.description && <small>{item.description}</small>}
                        </button>
                    ))}
                </div>
            )}
        </div>
    );
}

const pad = value => String(value).padStart(2, '0');

function dateKey(date) {
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function parseDate(value) {
    if (!value) return new Date();

    const [year, month, day] = value.slice(0, 10).split('-').map(Number);

    return new Date(year, month - 1, day);
}

function shiftDate(date, days) {
    const result = new Date(date);
    result.setDate(result.getDate() + days);
    return result;
}

function monthStart(date) {
    return new Date(date.getFullYear(), date.getMonth(), 1);
}

function weekStart(date) {
    const result = new Date(date);

    result.setDate(result.getDate() - ((result.getDay() + 6) % 7));
    result.setHours(0, 0, 0, 0);

    return result;
}

function sameDate(a, b) {
    return dateKey(a) === dateKey(b);
}

function formatMonth(date) {
    return new Intl.DateTimeFormat('ru-RU', {
        month: 'long',
        year: 'numeric'
    }).format(date);
}

function formatLongDate(date) {
    return new Intl.DateTimeFormat('ru-RU', {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
        year: 'numeric'
    }).format(date);
}

function formatShortDate(date) {
    return new Intl.DateTimeFormat('ru-RU', {
        day: 'numeric',
        month: 'short'
    }).format(date);
}

function formatTime(value) {
    return value ? value.slice(0, 5) : '';
}

function eventTime(entry) {
    if (entry.startTime && entry.endTime) {
        return `${formatTime(entry.startTime)}–${formatTime(entry.endTime)}`;
    }

    if (entry.startTime) return `С ${formatTime(entry.startTime)}`;
    if (entry.endTime) return `До ${formatTime(entry.endTime)}`;

    return 'Время не указано';
}

function createEmptyScheduleForm(date = dateKey(new Date())) {
    return {
        title: '',
        description: '',
        scheduledDate: date,
        startTime: '',
        endTime: '',
        courseId: '',
        lessonId: '',
        assignmentId: ''
    };
}

const WEEKDAYS = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];

function Modal({ title, subtitle, onClose, children, wide = false }) {
    useEffect(() => {
        function handleKeyDown(event) {
            if (event.key === 'Escape') onClose();
        }

        window.addEventListener('keydown', handleKeyDown);

        return () => window.removeEventListener('keydown', handleKeyDown);
    }, [onClose]);

    return (
        <div
            className="learning-modal-backdrop"
            onMouseDown={event => {
                if (event.target === event.currentTarget) onClose();
            }}
        >
            <section
                className={`learning-modal${wide ? ' learning-modal-wide' : ''}`}
                role="dialog"
                aria-modal="true"
                aria-label={title}
            >
                <header className="learning-modal-header">
                    <div>
                        {subtitle && <span>{subtitle}</span>}
                        <h3>{title}</h3>
                    </div>

                    <button
                        type="button"
                        className="learning-editor-close"
                        onClick={onClose}
                        aria-label="Закрыть окно"
                    >
                        ×
                    </button>
                </header>

                {children}
            </section>
        </div>
    );
}

export default function AdminUserLearning({
    user,
    onBack,
    currentUserRole = '',
    currentUserPermissions = []
}) {
    const isAdmin = currentUserRole === 'ADMIN';
    const isLearnerAccount = ['STUDENT', 'ADULT_STUDENT'].includes(user.role);
    const canManageCourseAccess = isLearnerAccount && (
        isAdmin || currentUserPermissions.includes('MANAGE_COURSE_ACCESS')
    );
    const canManageSchedule = isLearnerAccount && (
        isAdmin || currentUserPermissions.includes('MANAGE_SCHEDULES')
    );
    const canViewGamification = isAdmin
        && ['STUDENT', 'ADULT_STUDENT'].includes(user.role);
    const initialTab = canManageCourseAccess
        ? 'courses'
        : canManageSchedule
            ? 'schedule'
            : canViewGamification
                ? 'gamification'
                : 'none';
    const [tab, setTab] = useState(initialTab);
    const [accesses, setAccesses] = useState([]);
    const [schedule, setSchedule] = useState([]);

    const [accessQuery, setAccessQuery] = useState('');
    const [accessFilter, setAccessFilter] = useState('all');
    const [accessModalOpen, setAccessModalOpen] = useState(false);
    const [editingAccess, setEditingAccess] = useState(null);
    const [reopeningAccess, setReopeningAccess] = useState(null);
    const [selectedAccessCourse, setSelectedAccessCourse] = useState(null);
    const [accessUntil, setAccessUntil] = useState(dateKey(new Date()));
    const [note, setNote] = useState('');

    const [scheduleForm, setScheduleForm] = useState(() => createEmptyScheduleForm());
    const [selectedScheduleCourse, setSelectedScheduleCourse] = useState(null);
    const [selectedScheduleLesson, setSelectedScheduleLesson] = useState(null);
    const [selectedScheduleAssignment, setSelectedScheduleAssignment] = useState(null);
    const [editingScheduleId, setEditingScheduleId] = useState(null);
    const [formOpen, setFormOpen] = useState(false);
    const [deletingSchedule, setDeletingSchedule] = useState(null);

    const [calendarView, setCalendarView] = useState('month');
    const [selectedDate, setSelectedDate] = useState(() => parseDate(dateKey(new Date())));
    const [message, setMessage] = useState('');
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const userId = user.id;
    const todayKey = dateKey(new Date());

    const courseSearchUrl = `${API_URL}/admin/users/courses/search`;

    const lessonSearchUrl = selectedScheduleCourse
        ? `${API_URL}/admin/users/courses/${selectedScheduleCourse.id}/lessons/search`
        : '';

    const assignmentSearchUrl = selectedScheduleLesson
        ? `${API_URL}/admin/users/lessons/${selectedScheduleLesson.id}/assignments/search`
        : '';

    const filteredAccesses = useMemo(() => {
        const query = accessQuery.trim().toLocaleLowerCase('ru-RU');

        return accesses.filter(access => {
            const matchesQuery = !query
                || (access.courseTitle || '').toLocaleLowerCase('ru-RU').includes(query)
                || (access.note || '').toLocaleLowerCase('ru-RU').includes(query);

            const matchesFilter = accessFilter === 'all'
                || (accessFilter === 'open' && access.enabled)
                || (accessFilter === 'closed' && !access.enabled);

            return matchesQuery && matchesFilter;
        });
    }, [accesses, accessQuery, accessFilter]);

    async function loadAccesses() {
        const data = await request(
            `${API_URL}/admin/users/${userId}/course-access`
);

setAccesses(Array.isArray(data) ? data : []);
}

async function loadSchedule() {
    const data = await request(
        `${API_URL}/admin/users/${userId}/schedule`
    );

    setSchedule(Array.isArray(data) ? data : []);
}

useEffect(() => {
    let active = true;

    async function load() {
        setLoading(true);
        setMessage('');

        try {
            const [accessData, scheduleData] = await Promise.all([
                canManageCourseAccess
                    ? request(`${API_URL}/admin/users/${userId}/course-access`)
                    : Promise.resolve([]),
                canManageSchedule
                    ? request(`${API_URL}/admin/users/${userId}/schedule`)
                    : Promise.resolve([])
            ]);

            if (!active) return;

            setAccesses(Array.isArray(accessData) ? accessData : []);
            setSchedule(Array.isArray(scheduleData) ? scheduleData : []);
        } catch (error) {
            if (active) {
                setMessage(`Не удалось загрузить данные: ${error.message}`);
            }
        } finally {
            if (active) setLoading(false);
        }
    }

    load();

    return () => {
        active = false;
    };
}, [userId, canManageCourseAccess, canManageSchedule]);

function openGrantModal() {
    setSelectedAccessCourse(null);
    setAccessUntil(dateKey(new Date()));
    setNote('');
    setAccessModalOpen(true);
    setMessage('');
}

async function grantAccess(event) {
    event.preventDefault();

    if (!selectedAccessCourse || !accessUntil) {
        setMessage('Найди и выбери курс, затем укажи дату окончания доступа.');
        return;
    }

    setSaving(true);
    setMessage('');

    try {
        await request(`${API_URL}/admin/users/${userId}/course-access`, {
            method: 'POST',
            body: JSON.stringify({
                courseId: Number(selectedAccessCourse.id),
                accessUntil,
                enabled: true,
                note
            })
        });

        await loadAccesses();

        setAccessModalOpen(false);
        setSelectedAccessCourse(null);
        setNote('');
        setMessage('Доступ к курсу сохранён.');
    } catch (error) {
        setMessage(`Не удалось выдать доступ: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

function openEditAccess(access) {
    setEditingAccess({
        ...access,
        accessUntil: access.accessUntil || todayKey,
        note: access.note || ''
    });

    setMessage('');
}

async function saveAccessEdit(event) {
    event.preventDefault();

    if (!editingAccess?.accessUntil) {
        setMessage('Укажи дату окончания доступа.');
        return;
    }

    setSaving(true);
    setMessage('');

    try {
        await request(
            `${API_URL}/admin/users/${userId}/course-access/${editingAccess.id}`,
            {
                method: 'PUT',
                body: JSON.stringify({
                    accessUntil: editingAccess.accessUntil,
                    enabled: editingAccess.enabled,
                    note: editingAccess.note
                })
            }
        );

        await loadAccesses();

        setEditingAccess(null);
        setMessage('Доступ обновлён.');
    } catch (error) {
        setMessage(`Не удалось изменить доступ: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

function openReopenAccess(access) {
    setReopeningAccess({
        ...access,
        accessUntil: access.accessUntil || todayKey,
        note: access.note || ''
    });

    setMessage('');
}

async function confirmReopenAccess(event) {
    event.preventDefault();

    if (!reopeningAccess?.accessUntil) {
        setMessage('Укажи дату окончания доступа.');
        return;
    }

    setSaving(true);
    setMessage('');

    try {
        await request(
            `${API_URL}/admin/users/${userId}/course-access/${reopeningAccess.id}`,
            {
                method: 'PUT',
                body: JSON.stringify({
                    accessUntil: reopeningAccess.accessUntil,
                    enabled: true,
                    note: reopeningAccess.note
                })
            }
        );

        await loadAccesses();

        setReopeningAccess(null);
        setMessage('Доступ открыт.');
    } catch (error) {
        setMessage(`Не удалось открыть доступ: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

async function toggleAccess(access) {
    if (!access.enabled) {
        openReopenAccess(access);
        return;
    }

    setSaving(true);
    setMessage('');

    try {
        await request(
            `${API_URL}/admin/users/${userId}/course-access/${access.id}`,
            {
                method: 'PUT',
                body: JSON.stringify({
                    accessUntil: access.accessUntil,
                    enabled: false,
                    note: access.note || ''
                })
            }
        );

        await loadAccesses();
        setMessage('Доступ закрыт.');
    } catch (error) {
        setMessage(`Не удалось закрыть доступ: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

function handleScheduleCourseSelect(course) {
    setSelectedScheduleCourse(course);
    setSelectedScheduleLesson(null);
    setSelectedScheduleAssignment(null);

    setScheduleForm(previous => ({
        ...previous,
        courseId: course ? String(course.id) : '',
        lessonId: '',
        assignmentId: ''
    }));
}

function handleScheduleLessonSelect(lesson) {
    setSelectedScheduleLesson(lesson);
    setSelectedScheduleAssignment(null);

    setScheduleForm(previous => ({
        ...previous,
        lessonId: lesson ? String(lesson.id) : '',
        assignmentId: ''
    }));
}

function handleScheduleAssignmentSelect(assignment) {
    setSelectedScheduleAssignment(assignment);

    setScheduleForm(previous => ({
        ...previous,
        assignmentId: assignment ? String(assignment.id) : ''
    }));
}

function openNewEvent(date = selectedDate, hour = null) {
    setEditingScheduleId(null);

    setScheduleForm({
        ...createEmptyScheduleForm(dateKey(date)),
        ...(hour !== null
            ? {
                startTime: `${pad(hour)}:00`,
                endTime: `${pad(Math.min(hour + 1, 23))}:00`
            }
            : {})
    });

    setSelectedScheduleCourse(null);
    setSelectedScheduleLesson(null);
    setSelectedScheduleAssignment(null);
    setFormOpen(true);
    setMessage('');
}

function resetScheduleForm() {
    setEditingScheduleId(null);
    setScheduleForm(createEmptyScheduleForm(dateKey(selectedDate)));
    setSelectedScheduleCourse(null);
    setSelectedScheduleLesson(null);
    setSelectedScheduleAssignment(null);
    setFormOpen(false);
}

function editSchedule(entry) {
    setEditingScheduleId(entry.id);

    setScheduleForm({
        title: entry.title || '',
        description: entry.description || '',
        scheduledDate: entry.scheduledDate || todayKey,
        startTime: formatTime(entry.startTime),
        endTime: formatTime(entry.endTime),
        courseId: entry.courseId ? String(entry.courseId) : '',
        lessonId: entry.lessonId ? String(entry.lessonId) : '',
        assignmentId: entry.assignmentId ? String(entry.assignmentId) : ''
    });

    setSelectedScheduleCourse(
        entry.courseId
            ? { id: entry.courseId, title: entry.courseTitle || '' }
            : null
    );

    setSelectedScheduleLesson(
        entry.lessonId
            ? { id: entry.lessonId, title: entry.lessonTitle || '' }
            : null
    );

    setSelectedScheduleAssignment(
        entry.assignmentId
            ? { id: entry.assignmentId, title: entry.assignmentTitle || '' }
            : null
    );

    setSelectedDate(parseDate(entry.scheduledDate));
    setFormOpen(true);
    setTab('schedule');
    setMessage('');
}

async function saveSchedule(event) {
    event.preventDefault();

    if (!scheduleForm.title.trim() || !scheduleForm.scheduledDate) {
        setMessage('Заполни название и дату события.');
        return;
    }

    if (
        scheduleForm.startTime
        && scheduleForm.endTime
        && scheduleForm.endTime < scheduleForm.startTime
    ) {
        setMessage('Время окончания не может быть раньше времени начала.');
        return;
    }

    if (scheduleForm.lessonId && !scheduleForm.courseId) {
        setMessage('Сначала выбери курс для урока.');
        return;
    }

    if (scheduleForm.assignmentId && !scheduleForm.lessonId) {
        setMessage('Сначала выбери урок для задания.');
        return;
    }

    setSaving(true);
    setMessage('');

    const payload = {
        ...scheduleForm,
        title: scheduleForm.title.trim(),
        courseId: scheduleForm.courseId
            ? Number(scheduleForm.courseId)
            : null,
        lessonId: scheduleForm.lessonId
            ? Number(scheduleForm.lessonId)
            : null,
        assignmentId: scheduleForm.assignmentId
            ? Number(scheduleForm.assignmentId)
            : null,
        startTime: scheduleForm.startTime || null,
        endTime: scheduleForm.endTime || null,
        enabled: true
    };

    try {
        const url = editingScheduleId
            ? `${API_URL}/admin/users/${userId}/schedule/${editingScheduleId}`
            : `${API_URL}/admin/users/${userId}/schedule`;

        await request(url, {
            method: editingScheduleId ? 'PUT' : 'POST',
            body: JSON.stringify(payload)
        });

        await loadSchedule();

        setSelectedDate(parseDate(scheduleForm.scheduledDate));
        setFormOpen(false);
        setEditingScheduleId(null);
        setScheduleForm(
            createEmptyScheduleForm(scheduleForm.scheduledDate)
        );
        setSelectedScheduleCourse(null);
        setSelectedScheduleLesson(null);
        setSelectedScheduleAssignment(null);
        setMessage('Расписание сохранено.');
    } catch (error) {
        setMessage(`Не удалось сохранить расписание: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

async function deleteScheduleEntry() {
    if (!deletingSchedule) return;

    setSaving(true);
    setMessage('');

    try {
        await request(
            `${API_URL}/admin/users/${userId}/schedule/${deletingSchedule.id}`,
            { method: 'DELETE' }
        );

        await loadSchedule();

        setMessage('Событие удалено.');
        setDeletingSchedule(null);
    } catch (error) {
        setMessage(`Не удалось удалить событие: ${error.message}`);
    } finally {
        setSaving(false);
    }
}

const monthDays = useMemo(() => {
    const first = monthStart(selectedDate);
    const start = weekStart(first);
    const last = new Date(
        selectedDate.getFullYear(),
        selectedDate.getMonth() + 1,
        0
    );
    const end = weekStart(last);

    end.setDate(end.getDate() + 6);

    const days = [];

    for (
        let current = new Date(start);
        current <= end;
        current = shiftDate(current, 1)
    ) {
        days.push(new Date(current));
    }

    return days;
}, [selectedDate]);

const weekDays = useMemo(() => {
    const start = weekStart(selectedDate);

    return Array.from(
        { length: 7 },
        (_, index) => shiftDate(start, index)
    );
}, [selectedDate]);

const eventsByDate = useMemo(() => {
    const result = {};

    schedule
        .filter(entry => entry.enabled !== false)
        .forEach(entry => {
            const key = (entry.scheduledDate || '').slice(0, 10);

            if (!key) return;

            if (!result[key]) result[key] = [];

            result[key].push(entry);
        });

    Object.values(result).forEach(events => {
        events.sort((a, b) => {
            const first = a.startTime || '99:99';
            const second = b.startTime || '99:99';

            return first.localeCompare(second);
        });
    });

    return result;
}, [schedule]);

const selectedEvents = eventsByDate[dateKey(selectedDate)] || [];

function moveCalendar(direction) {
    if (calendarView === 'month') {
        setSelectedDate(new Date(
            selectedDate.getFullYear(),
            selectedDate.getMonth() + direction,
            1
        ));
    } else if (calendarView === 'week') {
        setSelectedDate(shiftDate(selectedDate, direction * 7));
    } else {
        setSelectedDate(shiftDate(selectedDate, direction));
    }
}

function calendarHeading() {
    if (calendarView === 'month') return formatMonth(selectedDate);

    if (calendarView === 'day') return formatLongDate(selectedDate);

    const start = weekStart(selectedDate);
    const end = shiftDate(start, 6);

    if (start.getMonth() === end.getMonth()) {
        return `${start.getDate()}–${end.getDate()} ${formatMonth(start)}`;
    }

    return `${formatShortDate(start)} – ${formatLongDate(end)}`;
}

function selectDate(date) {
    setSelectedDate(
        new Date(date.getFullYear(), date.getMonth(), date.getDate())
    );
}

function renderEvent(entry, compact = false) {
    return (
        <button
            key={entry.id}
            type="button"
            className={`learning-calendar-event${compact ? ' compact' : ''}`}
            onClick={event => {
                event.stopPropagation();
                editSchedule(entry);
            }}
            title={`${entry.title} — ${eventTime(entry)}`}
        >
            {entry.startTime && (
                <span className="learning-calendar-event-time">
                        {formatTime(entry.startTime)}
                    </span>
            )}

            <span className="learning-calendar-event-title">
                    {entry.title}
                </span>
        </button>
    );
}

function renderMonthCalendar() {
    return (
        <div className="learning-month-calendar">
            <div className="learning-weekday-row">
                {WEEKDAYS.map(day => (
                    <div key={day}>{day}</div>
                ))}
            </div>

            <div className="learning-month-grid">
                {monthDays.map(date => {
                    const key = dateKey(date);
                    const events = eventsByDate[key] || [];
                    const inMonth = date.getMonth() === selectedDate.getMonth();

                    return (
                        <button
                            key={key}
                            type="button"
                            className={[
                                'learning-calendar-cell',
                                !inMonth ? 'outside-month' : '',
                                key === todayKey ? 'is-today' : '',
                                sameDate(date, selectedDate) ? 'is-selected' : ''
                            ].filter(Boolean).join(' ')}
                            onClick={() => selectDate(date)}
                        >
                                <span className="learning-calendar-day-number">
                                    {date.getDate()}
                                </span>

                            <span className="learning-calendar-cell-events">
                                    {events
                                        .slice(0, 3)
                                        .map(entry => renderEvent(entry, true))}

                                {events.length > 3 && (
                                    <span className="learning-calendar-more">
                                            + ещё {events.length - 3}
                                        </span>
                                )}
                                </span>

                            {events.length > 0 && (
                                <span className="learning-calendar-event-count">
                                        {events.length}
                                    </span>
                            )}
                        </button>
                    );
                })}
            </div>
        </div>
    );
}

function renderWeekCalendar() {
    return (
        <div className="learning-week-calendar">
            {weekDays.map(date => {
                const key = dateKey(date);
                const events = eventsByDate[key] || [];

                return (
                    <div
                        key={key}
                        className={[
                            'learning-week-column',
                            key === todayKey ? 'is-today' : '',
                            sameDate(date, selectedDate) ? 'is-selected' : ''
                        ].filter(Boolean).join(' ')}
                    >
                        <button
                            type="button"
                            className="learning-week-heading"
                            onClick={() => selectDate(date)}
                        >
                            <span>{WEEKDAYS[(date.getDay() + 6) % 7]}</span>
                            <strong>{date.getDate()}</strong>
                            <small>
                                {events.length
                                    ? `${events.length} событий`
                                    : 'Нет событий'}
                            </small>
                        </button>

                        <button
                            type="button"
                            className="learning-week-add"
                            onClick={() => {
                                selectDate(date);
                                openNewEvent(date);
                            }}
                        >
                            + Добавить
                        </button>

                        <div className="learning-week-events">
                            {events.map(entry => renderEvent(entry))}
                        </div>
                    </div>
                );
            })}
        </div>
    );
}

function renderDayCalendar() {
    const hours = Array.from({ length: 16 }, (_, index) => index + 7);

    return (
        <div className="learning-day-calendar">
            <div className="learning-day-heading">
                <div>
                    <span>{WEEKDAYS[(selectedDate.getDay() + 6) % 7]}</span>
                    <strong>{selectedDate.getDate()}</strong>
                    <small>{formatLongDate(selectedDate)}</small>
                </div>

                <button
                    type="button"
                    onClick={() => openNewEvent(selectedDate)}
                >
                    + Добавить событие
                </button>
            </div>

            <div className="learning-day-timeline">
                {hours.map(hour => {
                    const hourEvents = selectedEvents.filter(entry =>
                        entry.startTime
                        && Number(entry.startTime.slice(0, 2)) === hour
                    );

                    return (
                        <div className="learning-day-hour" key={hour}>
                                <span className="learning-day-hour-label">
                                    {pad(hour)}:00
                                </span>

                            <div className="learning-day-hour-content">
                                {hourEvents.map(entry => renderEvent(entry))}

                                <button
                                    type="button"
                                    className="learning-day-slot-add"
                                    onClick={() => openNewEvent(selectedDate, hour)}
                                    aria-label={`Добавить событие на ${pad(hour)}:00`}
                                >
                                    +
                                </button>
                            </div>
                        </div>
                    );
                })}
            </div>

            {selectedEvents.some(entry => !entry.startTime) && (
                <div className="learning-day-untimed">
                    <h4>События без указанного времени</h4>

                    {selectedEvents
                        .filter(entry => !entry.startTime)
                        .map(entry => renderEvent(entry))}
                </div>
            )}
        </div>
    );
}

return (
    <section className="admin-user-learning">
        <div className="admin-user-learning-header">
            <div>
                <h2>Обучение: {user.fullName || user.email}</h2>
                <p>Пользователь №{userId}</p>
            </div>

            <button type="button" onClick={onBack}>
                Назад к пользователям
            </button>
        </div>

        {message && (
            <p className="admin-user-learning-message" role="status">
                {message}
            </p>
        )}

        <div className="admin-user-learning-tabs">
            {canManageCourseAccess && (
                <button
                    type="button"
                    className={tab === 'courses' ? 'active' : ''}
                    onClick={() => setTab('courses')}
                >
                    Доступ к курсам
                </button>
            )}

            {canManageSchedule && (
                <button
                    type="button"
                    className={tab === 'schedule' ? 'active' : ''}
                    onClick={() => setTab('schedule')}
                >
                    Расписание
                </button>
            )}

            {canViewGamification && (
                <button
                    type="button"
                    className={tab === 'gamification' ? 'active' : ''}
                    onClick={() => setTab('gamification')}
                >
                    Игровой прогресс
                </button>
            )}
        </div>

        {canViewGamification && tab === 'gamification' && (
            <AdminUserGamification userId={userId} />
        )}
        {!isLearnerAccount && user.role !== 'PARENT'
            && !canManageCourseAccess && !canManageSchedule && !canViewGamification && (
                <p className="admin-user-learning-message" role="status">
                    У сотрудника нет разрешений на просмотр этих разделов.
                </p>
            )}

        {loading && <p>Загружаю данные...</p>}

        {canManageCourseAccess && tab === 'courses' && (
            <>
                <div className="learning-access-toolbar">
                    <div>
                        <h3>Доступы ученика</h3>
                        <p>Управляй курсами, сроками и статусами доступа.</p>
                    </div>

                    <button
                        type="button"
                        className="learning-calendar-primary"
                        onClick={openGrantModal}
                    >
                        + Добавить курс
                    </button>
                </div>

                <div className="learning-access-filters">
                    <input
                        type="search"
                        value={accessQuery}
                        onChange={event => setAccessQuery(event.target.value)}
                        placeholder="Поиск по названию курса или примечанию..."
                        aria-label="Поиск доступов"
                    />

                    <div className="learning-access-filter-switch">
                        {[
                            ['all', 'Все'],
                            ['open', 'Открытые'],
                            ['closed', 'Закрытые']
                        ].map(([value, label]) => (
                            <button
                                key={value}
                                type="button"
                                className={accessFilter === value ? 'active' : ''}
                                onClick={() => setAccessFilter(value)}
                            >
                                {label}
                            </button>
                        ))}
                    </div>
                </div>

                {filteredAccesses.length === 0 ? (
                    <div className="learning-empty-state">
                        <span>▦</span>

                        <strong>
                            {accesses.length === 0
                                ? 'У ученика пока нет назначенных курсов'
                                : 'По заданным условиям ничего не найдено'}
                        </strong>

                        <p>Добавь курс или измени параметры поиска.</p>

                        {accesses.length === 0 && (
                            <button
                                type="button"
                                onClick={openGrantModal}
                            >
                                + Добавить курс
                            </button>
                        )}
                    </div>
                ) : (
                    <div className="admin-user-learning-list">
                        {filteredAccesses.map(access => (
                            <article
                                key={access.id}
                                className={!access.enabled
                                    ? 'learning-access-disabled'
                                    : ''}
                            >
                                <div className="learning-access-card-heading">
                                    <strong>{access.courseTitle}</strong>

                                    <span
                                        className={`learning-access-status ${
                                            access.enabled ? 'is-open' : 'is-closed'
                                        }`}
                                    >
                                            {access.enabled
                                                ? 'Доступ открыт'
                                                : 'Доступ закрыт'}
                                        </span>
                                </div>

                                <p>
                                    Доступ до: {access.accessUntil || 'Не указано'}
                                </p>

                                {access.note && <p>{access.note}</p>}

                                <div className="learning-access-actions">
                                    {access.enabled && (
                                        <button
                                            type="button"
                                            disabled={saving}
                                            onClick={() => openEditAccess(access)}
                                        >
                                            Изменить срок
                                        </button>
                                    )}

                                    <button
                                        type="button"
                                        disabled={saving}
                                        onClick={() => toggleAccess(access)}
                                    >
                                        {access.enabled
                                            ? 'Закрыть доступ'
                                            : 'Открыть доступ'}
                                    </button>
                                </div>
                            </article>
                        ))}
                    </div>
                )}
            </>
        )}

        {canManageSchedule && tab === 'schedule' && (
            <div className="learning-schedule">
                <div className="learning-calendar-toolbar">
                    <div className="learning-calendar-navigation">
                        <button
                            type="button"
                            onClick={() => moveCalendar(-1)}
                            aria-label="Предыдущий период"
                        >
                            ‹
                        </button>

                        <button
                            type="button"
                            onClick={() => setSelectedDate(parseDate(todayKey))}
                        >
                            Сегодня
                        </button>

                        <button
                            type="button"
                            onClick={() => moveCalendar(1)}
                            aria-label="Следующий период"
                        >
                            ›
                        </button>
                    </div>

                    <h3 className="learning-calendar-title">
                        {calendarHeading()}
                    </h3>

                    <div className="learning-calendar-view-switch">
                        {[
                            ['month', 'Месяц'],
                            ['week', 'Неделя'],
                            ['day', 'День']
                        ].map(([value, label]) => (
                            <button
                                key={value}
                                type="button"
                                className={calendarView === value ? 'active' : ''}
                                onClick={() => setCalendarView(value)}
                            >
                                {label}
                            </button>
                        ))}
                    </div>
                </div>

                <div className="learning-calendar-summary">
                    <div>
                        <span className="learning-calendar-summary-icon">▦</span>

                        <div>
                            <strong>
                                {schedule.filter(
                                    entry => entry.enabled !== false
                                ).length}
                            </strong>
                            <span>активных событий</span>
                        </div>
                    </div>

                    <div>
                        <span className="learning-calendar-summary-icon">◷</span>

                        <div>
                            <strong>{selectedEvents.length}</strong>
                            <span>на выбранную дату</span>
                        </div>
                    </div>

                    <button
                        type="button"
                        className="learning-calendar-primary"
                        onClick={() => openNewEvent(selectedDate)}
                    >
                        + Новое событие
                    </button>
                </div>

                <div className={`learning-calendar-surface view-${calendarView}`}>
                    {calendarView === 'month' && renderMonthCalendar()}
                    {calendarView === 'week' && renderWeekCalendar()}
                    {calendarView === 'day' && renderDayCalendar()}
                </div>

                <div className="learning-selected-date">
                    <div>
                        <span>Выбранная дата</span>
                        <h3>{formatLongDate(selectedDate)}</h3>
                    </div>

                    <button
                        type="button"
                        onClick={() => openNewEvent(selectedDate)}
                    >
                        + Добавить на эту дату
                    </button>
                </div>

                <div className="learning-upcoming">
                    <div className="learning-upcoming-heading">
                        <div>
                            <span>ПЛАН НА ДЕНЬ</span>
                            <h3>События выбранной даты</h3>
                        </div>

                        <span className="learning-upcoming-count">
                                {selectedEvents.length}
                            </span>
                    </div>

                    {selectedEvents.length === 0 ? (
                        <div className="learning-empty-state">
                            <span>▦</span>
                            <strong>На эту дату событий пока нет</strong>
                            <p>
                                Добавь занятие, домашнее задание или другое событие.
                            </p>

                            <button
                                type="button"
                                onClick={() => openNewEvent(selectedDate)}
                            >
                                + Создать событие
                            </button>
                        </div>
                    ) : (
                        <div className="learning-upcoming-list">
                            {selectedEvents.map(entry => (
                                <article
                                    key={entry.id}
                                    className="learning-upcoming-card"
                                >
                                    <div className="learning-upcoming-marker" />

                                    <div className="learning-upcoming-time">
                                        {eventTime(entry)}
                                    </div>

                                    <div className="learning-upcoming-content">
                                        <strong>{entry.title}</strong>

                                        {entry.description && (
                                            <p>{entry.description}</p>
                                        )}

                                        {entry.courseTitle && (
                                            <p>Курс: {entry.courseTitle}</p>
                                        )}

                                        {entry.lessonTitle && (
                                            <p>Урок: {entry.lessonTitle}</p>
                                        )}

                                        {entry.assignmentTitle && (
                                            <p>Задание: {entry.assignmentTitle}</p>
                                        )}
                                    </div>

                                    <button
                                        type="button"
                                        onClick={() => editSchedule(entry)}
                                    >
                                        Редактировать
                                    </button>

                                    <button
                                        type="button"
                                        className="learning-delete-event-button"
                                        onClick={() => setDeletingSchedule(entry)}
                                    >
                                        Удалить
                                    </button>
                                </article>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        )}

        {accessModalOpen && (
            <Modal
                title="Добавить курс"
                subtitle="ДОСТУП К ОБУЧЕНИЮ"
                onClose={() => !saving && setAccessModalOpen(false)}
            >
                <form
                    onSubmit={grantAccess}
                    className="learning-modal-form"
                >
                    <SearchPicker
                        key={`access-${selectedAccessCourse?.id ?? ''}-${selectedAccessCourse?.title ?? ''}`}
                        label="Найти курс"
                        value={selectedAccessCourse?.id || ''}
                        selected={selectedAccessCourse}
                        onSelect={setSelectedAccessCourse}
                        searchUrl={courseSearchUrl}
                        placeholder="Начни вводить название курса..."
                        required
                        emptyLabel="Такого курса нет"
                    />

                    <label>
                        Доступен до
                        <input
                            type="date"
                            value={accessUntil}
                            onChange={event => setAccessUntil(event.target.value)}
                            required
                        />
                    </label>

                    <label>
                        Примечание
                        <textarea
                            value={note}
                            onChange={event => setNote(event.target.value)}
                            maxLength={1000}
                            placeholder="Например, продление обучения"
                        />
                    </label>

                    <div className="learning-event-form-actions">
                        <button
                            type="button"
                            className="learning-secondary-button"
                            disabled={saving}
                            onClick={() => setAccessModalOpen(false)}
                        >
                            Отмена
                        </button>

                        <button
                            type="submit"
                            className="learning-calendar-primary"
                            disabled={saving}
                        >
                            {saving ? 'Сохраняю...' : 'Выдать доступ'}
                        </button>
                    </div>
                </form>
            </Modal>
        )}

        {editingAccess && (
            <Modal
                title="Изменить доступ"
                subtitle={editingAccess.courseTitle}
                onClose={() => !saving && setEditingAccess(null)}
            >
                <form
                    onSubmit={saveAccessEdit}
                    className="learning-modal-form"
                >
                    <label>
                        Последний день доступа
                        <input
                            type="date"
                            value={editingAccess.accessUntil}
                            onChange={event => setEditingAccess({
                                ...editingAccess,
                                accessUntil: event.target.value
                            })}
                            required
                        />
                    </label>

                    <label>
                        Примечание администратора
                        <textarea
                            value={editingAccess.note}
                            onChange={event => setEditingAccess({
                                ...editingAccess,
                                note: event.target.value
                            })}
                            maxLength={1000}
                            placeholder="Примечание не обязательно"
                        />
                    </label>

                    <div className="learning-event-form-actions">
                        <button
                            type="button"
                            className="learning-secondary-button"
                            disabled={saving}
                            onClick={() => setEditingAccess(null)}
                        >
                            Отмена
                        </button>

                        <button
                            type="submit"
                            className="learning-calendar-primary"
                            disabled={saving}
                        >
                            {saving
                                ? 'Сохраняю...'
                                : 'Сохранить изменения'}
                        </button>
                    </div>
                </form>
            </Modal>
        )}

        {reopeningAccess && (
            <Modal
                title="Открыть доступ"
                subtitle={reopeningAccess.courseTitle}
                onClose={() => !saving && setReopeningAccess(null)}
            >
                <form
                    onSubmit={confirmReopenAccess}
                    className="learning-modal-form"
                >
                    <p>
                        Укажи новый срок доступа и при необходимости добавь примечание.
                    </p>

                    <label>
                        Последний день доступа
                        <input
                            type="date"
                            value={reopeningAccess.accessUntil}
                            onChange={event => setReopeningAccess({
                                ...reopeningAccess,
                                accessUntil: event.target.value
                            })}
                            required
                        />
                    </label>

                    <label>
                        Примечание администратора
                        <textarea
                            value={reopeningAccess.note}
                            onChange={event => setReopeningAccess({
                                ...reopeningAccess,
                                note: event.target.value
                            })}
                            maxLength={1000}
                            placeholder="Примечание не обязательно"
                        />
                    </label>

                    <div className="learning-event-form-actions">
                        <button
                            type="button"
                            className="learning-secondary-button"
                            disabled={saving}
                            onClick={() => setReopeningAccess(null)}
                        >
                            Отмена
                        </button>

                        <button
                            type="submit"
                            className="learning-calendar-primary"
                            disabled={saving}
                        >
                            {saving
                                ? 'Сохраняю...'
                                : 'Сохранить и открыть доступ'}
                        </button>
                    </div>
                </form>
            </Modal>
        )}

        {formOpen && (
            <Modal
                title={editingScheduleId
                    ? 'Редактирование события'
                    : 'Новое событие'}
                subtitle={editingScheduleId
                    ? 'ИЗМЕНЕНИЕ РАСПИСАНИЯ'
                    : 'РАСПИСАНИЕ УЧЕНИКА'}
                onClose={() => !saving && resetScheduleForm()}
                wide
            >
                <form
                    onSubmit={saveSchedule}
                    className="learning-event-form learning-modal-form"
                >
                    <label className="learning-field-wide">
                        Название события
                        <input
                            value={scheduleForm.title}
                            onChange={event => setScheduleForm({
                                ...scheduleForm,
                                title: event.target.value
                            })}
                            maxLength={200}
                            placeholder="Например, занятие по математике"
                            required
                        />
                    </label>

                    <label className="learning-field-wide">
                        Описание
                        <textarea
                            value={scheduleForm.description}
                            onChange={event => setScheduleForm({
                                ...scheduleForm,
                                description: event.target.value
                            })}
                            maxLength={2000}
                            placeholder="Что нужно сделать или изучить?"
                        />
                    </label>

                    <label>
                        Дата
                        <input
                            type="date"
                            value={scheduleForm.scheduledDate}
                            onChange={event => setScheduleForm({
                                ...scheduleForm,
                                scheduledDate: event.target.value
                            })}
                            required
                        />
                    </label>

                    <label>
                        Начало
                        <input
                            type="time"
                            value={scheduleForm.startTime}
                            onChange={event => setScheduleForm({
                                ...scheduleForm,
                                startTime: event.target.value
                            })}
                        />
                    </label>

                    <label>
                        Окончание
                        <input
                            type="time"
                            value={scheduleForm.endTime}
                            onChange={event => setScheduleForm({
                                ...scheduleForm,
                                endTime: event.target.value
                            })}
                        />
                    </label>

                    <div className="learning-optional-fields learning-field-wide">
                        <h4>Материалы обучения</h4>

                        <p className="learning-link-hint">
                            Введи часть названия и выбери результат.
                            Идентификаторы передаются автоматически.
                        </p>

                        <div className="learning-optional-grid">
                            <SearchPicker
                                key={`schedule-course-${selectedScheduleCourse?.id ?? ''}-${selectedScheduleCourse?.title ?? ''}`}
                                label="Курс"
                                value={selectedScheduleCourse?.id || ''}
                                selected={selectedScheduleCourse}
                                onSelect={handleScheduleCourseSelect}
                                searchUrl={courseSearchUrl}
                                placeholder="Начни вводить название курса..."
                                emptyLabel="Такого курса нет"
                                clearLabel="Убрать курс"
                            />

                            <SearchPicker
                                key={`schedule-lesson-${selectedScheduleLesson?.id ?? ''}-${selectedScheduleLesson?.title ?? ''}-${selectedScheduleCourse?.id ?? ''}`}
                                label="Урок"
                                value={selectedScheduleLesson?.id || ''}
                                selected={selectedScheduleLesson}
                                onSelect={handleScheduleLessonSelect}
                                searchUrl={lessonSearchUrl}
                                placeholder={selectedScheduleCourse
                                    ? 'Введи название урока...'
                                    : 'Сначала выбери курс'}
                                disabled={!selectedScheduleCourse}
                                emptyLabel="Такого урока нет в этом курсе"
                                clearLabel="Убрать урок"
                            />

                            <SearchPicker
                                key={`schedule-assignment-${selectedScheduleAssignment?.id ?? ''}-${selectedScheduleAssignment?.title ?? ''}-${selectedScheduleLesson?.id ?? ''}`}
                                label="Задание"
                                value={selectedScheduleAssignment?.id || ''}
                                selected={selectedScheduleAssignment}
                                onSelect={handleScheduleAssignmentSelect}
                                searchUrl={assignmentSearchUrl}
                                placeholder={selectedScheduleLesson
                                    ? 'Введи название задания...'
                                    : 'Сначала выбери урок'}
                                disabled={!selectedScheduleLesson}
                                emptyLabel="Такого задания нет в этом уроке"
                                clearLabel="Убрать задание"
                            />
                        </div>
                    </div>

                    <div className="learning-event-form-actions learning-field-wide">
                        {editingScheduleId && (
                            <button
                                type="button"
                                className="learning-delete-event-button"
                                disabled={saving}
                                onClick={() => {
                                    const entry = schedule.find(
                                        item => item.id === editingScheduleId
                                    );

                                    if (entry) {
                                        setDeletingSchedule(entry);
                                        setFormOpen(false);
                                    }
                                }}
                            >
                                Удалить событие
                            </button>
                        )}

                        <button
                            type="button"
                            className="learning-secondary-button"
                            disabled={saving}
                            onClick={resetScheduleForm}
                        >
                            Отмена
                        </button>

                        <button
                            type="submit"
                            className="learning-calendar-primary"
                            disabled={saving}
                        >
                            {saving
                                ? 'Сохраняю...'
                                : editingScheduleId
                                    ? 'Сохранить изменения'
                                    : 'Сохранить событие'}
                        </button>
                    </div>
                </form>
            </Modal>
        )}

        {deletingSchedule && (
            <Modal
                title="Удалить событие?"
                subtitle="ПОДТВЕРЖДЕНИЕ ДЕЙСТВИЯ"
                onClose={() => !saving && setDeletingSchedule(null)}
            >
                <div className="learning-modal-form">
                    <p>
                        Событие «{deletingSchedule.title}» будет удалено
                        из расписания. Это действие нельзя отменить.
                    </p>

                    <div className="learning-event-form-actions">
                        <button
                            type="button"
                            className="learning-secondary-button"
                            disabled={saving}
                            onClick={() => setDeletingSchedule(null)}
                        >
                            Отмена
                        </button>

                        <button
                            type="button"
                            className="learning-delete-event-button"
                            disabled={saving}
                            onClick={deleteScheduleEntry}
                        >
                            {saving ? 'Удаляю...' : 'Да, удалить'}
                        </button>
                    </div>
                </div>
            </Modal>
        )}
    </section>
);
}
