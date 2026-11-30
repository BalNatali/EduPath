import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import './App.css';
import './CabinetPage.css';
import EntranceDiagnostic from './EntranceDiagnostic';
import StudentSubmissionFileUpload from './StudentSubmissionFileUpload';
import { downloadPrivateAssignmentFile, downloadPrivateFile } from './privateAssignmentFile';
import ScheduleCalendar from './ScheduleCalendar';
import GamificationWidget from './GamificationWidget';
import StudentAchievements from './StudentAchievements';
import useLessonVideoSrc from './useLessonVideoSrc.js';
import { API_URL, SERVER_URL } from './config.js';

const ESSAY_MAX_LENGTH = 100000;


// Преобразую адрес загруженного файла в полный адрес backend.
function lessonFileUrl(path) {
    if (!path) return '';
    if (/^https?:\/\//i.test(path)) return path;

    const baseUrl = API_URL.replace('/api', '');
    return `${baseUrl}${path.startsWith('/') ? path : `/${path}`}`;
}


const NAVIGATION = [
    { id: 'home', label: 'Главная', icon: '⌂' },
    { id: 'path', label: 'Учебный путь', icon: '↗' },
    { id: 'diagnostic', label: 'Входная диагностика', icon: '✓' },
    { id: 'schedule', label: 'Расписание', icon: '▦' },
    { id: 'reviews', label: 'Проверка заданий', icon: '✎' },
    { id: 'profile', label: 'Профиль', icon: '○' },
];

const WEEK_DAYS = [
    { value: 'MONDAY', label: 'Пн' },
    { value: 'TUESDAY', label: 'Вт' },
    { value: 'WEDNESDAY', label: 'Ср' },
    { value: 'THURSDAY', label: 'Чт' },
    { value: 'FRIDAY', label: 'Пт' },
    { value: 'SATURDAY', label: 'Сб' },
    { value: 'SUNDAY', label: 'Вс' },
];

const DEFAULT_SCHEDULE_PREFERENCES = {
    days: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'],
    startTime: '18:00',
    lessonsPerDay: 1,
};

// Определяю часовой пояс устройства и готовлю список доступных зон.
function detectBrowserTimeZone() {
    try {
        return Intl.DateTimeFormat().resolvedOptions().timeZone
            || 'Europe/Moscow';
    } catch {
        return 'Europe/Moscow';
    }
}

const BROWSER_TIME_ZONE = detectBrowserTimeZone();

const TIME_ZONE_OPTIONS = (() => {
    let supportedZones;

    try {
        supportedZones = typeof Intl.supportedValuesOf === 'function'
            ? Intl.supportedValuesOf('timeZone')
            : [];
    } catch {
        supportedZones = [];
    }

    return [...new Set([
        BROWSER_TIME_ZONE,
        'Europe/Moscow',
        'Europe/Berlin',
        'Europe/Kaliningrad',
        ...supportedZones,
    ])].sort((a, b) => a.localeCompare(b, 'ru'));
})();

function readToken() {
    return localStorage.getItem('edupath_token');
}

async function api(path, options = {}) {
    const token = readToken();

    const headers = {
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
    };

    const response = await fetch(`${API_URL}${path}`, {
        ...options,
        headers,
    });

    if (response.status === 204) {
        return null;
    }

    const contentType = response.headers.get('content-type') || '';
    const result = contentType.includes('application/json')
        ? await response.json()
        : await response.text();

    if (!response.ok) {
        const message = typeof result === 'string'
            ? result
            : result?.message || result?.detail || result?.error;

        throw new Error(message || `Ошибка запроса: ${response.status}`);
    }

    return result;
}

function formatDate(value) {
    if (!value) return 'Не указана';

    const date = new Date(`${String(value).slice(0, 10)}T00:00:00`);

    if (Number.isNaN(date.getTime())) return String(value);

    return date.toLocaleDateString('ru-RU', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
    });
}

function normalizeArray(value) {
    if (Array.isArray(value)) return value;
    if (Array.isArray(value?.content)) return value.content;
    if (Array.isArray(value?.items)) return value.items;
    if (Array.isArray(value?.data)) return value.data;
    return [];
}

// Формирую стабильный случайный порядок карточек в рамках открытия кабинета.
function matchingShuffleHash(value) {
    let hash = 2166136261;
    for (const character of String(value)) {
        hash = Math.imul(hash ^ character.charCodeAt(0), 16777619);
    }
    return hash >>> 0;
}

// Восстанавливаю последние сохранённые ответы ученика для всех типов заданий.
function restoreAssignmentAnswersFromAttempts(attempts) {
    const restored = {
        assignmentAnswers: {},
        matchingAnswers: {},
        handwritingUrls: {},
    };
    const processedAssignmentIds = new Set();

    attempts.forEach(attempt => {
        const assignmentId = attempt?.assignmentId ?? attempt?.assignment?.id;
        const type = String(
            attempt?.assignmentType ?? attempt?.assignment?.assignmentType ?? ''
        ).toUpperCase();

        if (assignmentId == null || !type) return;

        const key = String(assignmentId);

        // История приходит от новых попыток к старым — беру только последнюю.
        if (processedAssignmentIds.has(key)) return;
        processedAssignmentIds.add(key);

        const rawAnswer = attempt?.submittedAnswer;
        if (rawAnswer == null || rawAnswer === '') return;

        if (type === 'TEST') {
            try {
                const parsed = typeof rawAnswer === 'string'
                    ? JSON.parse(rawAnswer)
                    : rawAnswer;

                if (Array.isArray(parsed)) {
                    restored.assignmentAnswers[key] = parsed.map(String);
                } else if (parsed != null) {
                    restored.assignmentAnswers[key] = [String(parsed)];
                }
            } catch {
                // Не восстанавливаю повреждённый ответ теста.
            }
            return;
        }

        if (type === 'MATCHING') {
            try {
                const parsed = typeof rawAnswer === 'string'
                    ? JSON.parse(rawAnswer)
                    : rawAnswer;

                if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
                    restored.matchingAnswers[key] = parsed;
                }
            } catch {
                // Не восстанавливаю повреждённые пары.
            }
            return;
        }

        if (type === 'HANDWRITING') {
            restored.handwritingUrls[key] = String(rawAnswer);
            return;
        }

        if (['TEXT', 'ESSAY', 'FILE_UPLOAD'].includes(type)) {
            restored.assignmentAnswers[key] = String(rawAnswer);
        }
    });

    return restored;
}

// Получаю дни недели из ответа API независимо от формата поля.
function normalizeScheduleDays(value) {
    let days = value;

    if (typeof days === 'string') {
        days = days.split(',').map(day => day.trim());
    }

    if (!Array.isArray(days)) {
        return DEFAULT_SCHEDULE_PREFERENCES.days;
    }

    const normalized = days
        .map(day => String(day).toUpperCase().trim())
        .filter(day => WEEK_DAYS.some(item => item.value === day));

    return normalized.length
        ? [...new Set(normalized)]
        : DEFAULT_SCHEDULE_PREFERENCES.days;
}

// Разбираю JSON-настройки заданий, которые backend передаёт строками.
function parseAssignmentList(value, wrapperKey) {
    if (Array.isArray(value)) return value;

    if (value && typeof value === 'object') {
        if (Array.isArray(value[wrapperKey])) return value[wrapperKey];
        if (Array.isArray(value.options)) return value.options;
        if (Array.isArray(value.pairs)) return value.pairs;
        return [];
    }

    if (typeof value !== 'string' || !value.trim()) return [];

    try {
        const parsed = JSON.parse(value);

        if (Array.isArray(parsed)) return parsed;

        if (parsed && typeof parsed === 'object') {
            if (Array.isArray(parsed[wrapperKey])) return parsed[wrapperKey];
            if (Array.isArray(parsed.options)) return parsed.options;
            if (Array.isArray(parsed.pairs)) return parsed.pairs;
        }
    } catch {
        // Не показываю некорректные настройки как варианты ответа.
    }

    return [];
}

function getRoleLabel(role) {
    const labels = {
        STUDENT: 'Ученик',
        ADULT_STUDENT: 'Взрослый ученик',
        PARENT: 'Родитель',
        MANAGER: 'Менеджер',
        LEADERSHIP: 'Руководитель',
        ADMIN: 'Администратор',
    };

    return labels[role] || 'Пользователь';
}

function getAssignmentType(assignment) {
    return String(assignment?.assignmentType || assignment?.type || 'TEXT')
        .toUpperCase();
}

function getAssignmentId(assignment) {
    return assignment?.id ?? assignment?.assignmentId;
}

function getLessonId(lesson) {
    return lesson?.id ?? lesson?.lessonId;
}

function getCourseId(course) {
    return course?.courseId ?? course?.id;
}

function getProgressStatus(progress) {
    return String(progress?.status || '').toUpperCase();
}

function isCompleted(progress) {
    return getProgressStatus(progress) === 'COMPLETED';
}

function getCourseProgress(course) {
    const value = Number(course?.progressPercent ?? course?.progress ?? 0);
    return Math.max(0, Math.min(100, Number.isFinite(value) ? value : 0));
}

function EmptyState({ title, text, action }) {
    return (
        <div className="cabinet-empty-state">
            <div className="cabinet-empty-icon">✦</div>
            <h3>{title}</h3>
            <p>{text}</p>
            {action}
        </div>
    );
}

function ProgressBar({ value = 0 }) {
    const percentage = Math.max(0, Math.min(100, Number(value) || 0));

    return (
        <div
            className="cabinet-progress-track"
            role="progressbar"
            aria-valuenow={percentage}
            aria-valuemin={0}
            aria-valuemax={100}
        >
            <div
                className="cabinet-progress-value"
                style={{ width: `${percentage}%` }}
            />
        </div>
    );
}

function CabinetPage() {
    const navigate = useNavigate();
    const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

    const [profile, setProfile] = useState(null);
    const [children, setChildren] = useState([]);
    const [selectedChildId, setSelectedChildId] = useState('');
    const [isParent, setIsParent] = useState(false);
    const [childDashboardOpen, setChildDashboardOpen] = useState(false);

    const [courses, setCourses] = useState([]);
    const [progress, setProgress] = useState([]);
    const [summary, setSummary] = useState({});
    const [attempts, setAttempts] = useState([]);
    const [schedule, setSchedule] = useState([]);
    const [adaptivePlan, setAdaptivePlan] = useState([]);
    const [nextCourse, setNextCourse] = useState(null);

    const [schedulePreferences, setSchedulePreferences] = useState(
        DEFAULT_SCHEDULE_PREFERENCES
    );
    const [savingSchedulePreferences, setSavingSchedulePreferences] = useState(false);

    const [page, setPage] = useState(() => {
        try {
            const savedPage = sessionStorage.getItem('edupath_cabinet_page');
            return NAVIGATION.some(item => item.id === savedPage)
                ? savedPage
                : 'home';
        } catch {
            return 'home';
        }
    });
    const [selectedCourseId, setSelectedCourseId] = useState(
        () => sessionStorage.getItem('edupath_cabinet_course') || ''
    );
    const [selectedLessonId, setSelectedLessonId] = useState(
        () => sessionStorage.getItem('edupath_cabinet_lesson') || ''
    );
    const [videoActivitySent, setVideoActivitySent] = useState(() => new Set());
    const [lessonStartedSent, setLessonStartedSent] = useState(() => new Set());
    const restoredPathRef = useRef(false);

    // Сохраняю открытую вкладку и выбранный урок при обновлении страницы.
    useEffect(() => {
        try {
            sessionStorage.setItem('edupath_cabinet_page', page);
            sessionStorage.setItem('edupath_cabinet_course', selectedCourseId);
            sessionStorage.setItem('edupath_cabinet_lesson', selectedLessonId);
        } catch {
            // Продолжаю работу кабинета, даже если хранилище браузера недоступно.
        }
    }, [page, selectedCourseId, selectedLessonId]);

    const [lessons, setLessons] = useState([]);
    const [lessonMaterials, setLessonMaterials] = useState([]);
    const [assignments, setAssignments] = useState([]);
    const [assignmentAnswers, setAssignmentAnswers] = useState({});
    const [matchingAnswers, setMatchingAnswers] = useState({});
    const [matchingSelected, setMatchingSelected] = useState({});
    const [matchingShuffleSeed] = useState(
        () => `${Date.now()}-${Math.random()}`
    );
    const [handwritingUrls, setHandwritingUrls] = useState({});
    const [feedbackByAssignment, setFeedbackByAssignment] = useState({});
    const [imagePreview, setImagePreview] = useState(null);

    // Открываю изображение отдельно, не изменяя выбор ответа.
    const openImagePreview = (event, alt) => {
        event.preventDefault();
        event.stopPropagation();
        setImagePreview({
            src: event.currentTarget.currentSrc || event.currentTarget.src,
            alt: alt || 'Увеличенное изображение',
        });
    };

    const handleImagePreviewKeyDown = (event, alt) => {
        if (event.key === 'Enter' || event.key === ' ') {
            openImagePreview(event, alt);
        }
    };

    // Закрываю увеличенное изображение клавишей Escape.
    useEffect(() => {
        if (!imagePreview) return undefined;

        const handleKeyDown = event => {
            if (event.key === 'Escape') setImagePreview(null);
        };

        document.addEventListener('keydown', handleKeyDown);
        return () => document.removeEventListener('keydown', handleKeyDown);
    }, [imagePreview]);
    const [lessonLoading, setLessonLoading] = useState(false);

    const [profileForm, setProfileForm] = useState({
        fullName: '',
        phone: '',
        telegramUsername: '',
        timeZone: BROWSER_TIME_ZONE,
    });

    const [linkEmail, setLinkEmail] = useState('');
    const [linkPassword, setLinkPassword] = useState('');
    const [notice, setNotice] = useState('');
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(true);
    const [savingProfile, setSavingProfile] = useState(false);
    const [savingAnswerId, setSavingAnswerId] = useState(null);

    const selectedLessonProgress = progress.find(item =>
        String(item?.lessonId ?? item?.lesson?.id) === String(selectedLessonId)
    ) || null;

    // Сохраняю начало урока при первом реальном действии с заданием.
    const markLessonStarted = useCallback(async () => {
        const lessonId = selectedLessonId;

        if (
            !lessonId
            || isParent
            || lessonStartedSent.has(String(lessonId))
        ) {
            return;
        }

        // Не отправляю повторные запросы для одного урока.
        setLessonStartedSent(previous => new Set(previous).add(String(lessonId)));

        try {
            await api(
                `/progress/lessons/${encodeURIComponent(lessonId)}/started`,
                { method: 'POST' }
            );

            const now = new Date().toISOString();

            // Обновляю локальный прогресс после подтверждения сервера.
            setProgress(previous => {
                const exists = previous.some(item =>
                    String(item?.lessonId ?? item?.lesson?.id) === String(lessonId)
                );

                if (exists) {
                    return previous.map(item =>
                        String(item?.lessonId ?? item?.lesson?.id) === String(lessonId)
                            ? {
                                ...item,
                                status: item.status === 'COMPLETED'
                                    ? item.status
                                    : 'IN_PROGRESS',
                                startedAt: item.startedAt || now,
                                updatedAt: now,
                            }
                            : item
                    );
                }

                return [
                    ...previous,
                    {
                        lessonId: Number(lessonId),
                        status: 'IN_PROGRESS',
                        startedAt: now,
                        updatedAt: now,
                    }
                ];
            });

            // Синхронизирую карточку выбранного курса после подтверждения начала урока.
            setCourses(previous => previous.map(course => {
                if (String(getCourseId(course)) !== String(selectedCourseId)) {
                    return course;
                }

                const currentLesson = lessons.find(lesson =>
                    String(getLessonId(lesson)) === String(lessonId)
                );

                return {
                    ...course,
                    resumeLessonId: lessonId,
                    resumeLessonTitle: currentLesson?.title ?? course.resumeLessonTitle,
                    resumeLessonStarted: true,
                };
            }));

            // Получаю актуальную карточку с сервера, чтобы подтвердить сохранённый статус.
            try {
                const courseData = await api('/profile/my-courses');
                setCourses(normalizeArray(courseData));
            } catch {
                // Сохраняю локальное обновление, если повторный запрос временно недоступен.
            }
        } catch (startError) {
            setLessonStartedSent(previous => {
                const next = new Set(previous);
                next.delete(String(lessonId));
                return next;
            });
            setError(
                startError.message
                || 'Не удалось сохранить начало урока.'
            );
        }
    }, [isParent, selectedLessonId, selectedCourseId, lessons, lessonStartedSent]);

    // Засчитываю видео после просмотра не менее 80% длительности.
    const handleVideoTimeUpdate = useCallback(async (event) => {
        const video = event.currentTarget;
        const lessonId = selectedLessonId;

        if (
            !lessonId
            || !video.duration
            || !Number.isFinite(video.duration)
            || video.currentTime / video.duration < 0.8
            || isParent
            || selectedLessonProgress?.videoWatched === true
            || videoActivitySent.has(String(lessonId))
        ) {
            return;
        }

        // Блокирую повторную отправку, пока запрос выполняется.
        setVideoActivitySent(previous => new Set(previous).add(String(lessonId)));

        try {
            await api(
                `/progress/lessons/${encodeURIComponent(lessonId)}/video-activity`,
                { method: 'POST' }
            );

            // Обновляю отметку просмотра без изменения статуса урока.
            setProgress(previous => {
                const exists = previous.some(item =>
                    String(item?.lessonId ?? item?.lesson?.id) === String(lessonId)
                );

                if (exists) {
                    return previous.map(item =>
                        String(item?.lessonId ?? item?.lesson?.id) === String(lessonId)
                            ? { ...item, videoWatched: true }
                            : item
                    );
                }

                return [
                    ...previous,
                    { lessonId: Number(lessonId), videoWatched: true }
                ];
            });
        } catch (activityError) {
            setVideoActivitySent(previous => {
                const next = new Set(previous);
                next.delete(String(lessonId));
                return next;
            });
            setError(
                activityError.message
                || 'Не удалось сохранить просмотр видео.'
            );
        }
    }, [isParent, selectedLessonId, selectedLessonProgress?.videoWatched, videoActivitySent]);


    const selectedCourse = useMemo(
        () => courses.find(course =>
            String(getCourseId(course)) === String(selectedCourseId)
        ) || null,
        [courses, selectedCourseId]
    );

    const selectedLesson = useMemo(
        () => lessons.find(lesson =>
            String(getLessonId(lesson)) === String(selectedLessonId)
        ) || null,
        [lessons, selectedLessonId]
    );

    // Получаю временную ссылку на видео после проверки доступа к уроку и продлеваю её во время просмотра.
    const {
        src: lessonVideoSrc,
        videoRef: lessonVideoRef,
        handleLoadedMetadata: handleVideoLoadedMetadata,
        handleError: handleVideoError,
    } = useLessonVideoSrc({
        lessonId: selectedLessonId,
        enabled: Boolean(selectedLesson?.videoUrl),
        loadStreamUrl: async lessonId => {
            const result = await api(`/lessons/${encodeURIComponent(lessonId)}/video/access`);
            return result?.streamUrl ? lessonFileUrl(result.streamUrl) : '';
        },
    });

    const completedLessonIds = useMemo(() => {
        const result = new Set();

        progress.forEach(item => {
            if (isCompleted(item)) {
                const id = item?.lessonId ?? item?.lesson?.id;

                if (id != null) {
                    result.add(String(id));
                }
            }
        });

        return result;
    }, [progress]);

    const completedCount = useMemo(
        () => progress.filter(isCompleted).length,
        [progress]
    );

    const activeCourses = useMemo(
        () => courses.filter(course => course?.available !== false
            && course?.enabled !== false),
        [courses]
    );

    const totalLessons = useMemo(
        () => courses.reduce(
            (sum, course) => sum + Number(course?.totalLessons || 0),
            0
        ),
        [courses]
    );

    const overallProgress = totalLessons > 0
        ? Math.round((completedCount / totalLessons) * 100)
        : Number(summary?.progressPercent || 0);

    const selectedChild = useMemo(
        () => children.find(child =>
            String(child?.id) === String(selectedChildId)
        ) || null,
        [children, selectedChildId]
    );

    const refreshProfile = useCallback(async () => {
        const result = await api('/profile');

        setProfile(result);
        setIsParent(result?.role === 'PARENT');

        setProfileForm({
            fullName: result?.fullName || '',
            phone: result?.phone || '',
            telegramUsername: result?.telegramUsername || '',
            timeZone: result?.timeZone || BROWSER_TIME_ZONE,
        });

        return result;
    }, []);

    // Загружаю персональные настройки расписания ученика.
    const refreshSchedulePreferences = useCallback(async () => {
        const result = await api('/profile/schedule-preferences');

        const days = normalizeScheduleDays(
            result?.days
            ?? result?.daysOfWeek
            ?? result?.selectedDays
        );

        setSchedulePreferences({
            days,
            startTime: String(
                result?.startTime || DEFAULT_SCHEDULE_PREFERENCES.startTime
            ).slice(0, 5),
            lessonsPerDay: Number(
                result?.lessonsPerDay
                ?? DEFAULT_SCHEDULE_PREFERENCES.lessonsPerDay
            ),
        });

        return result;
    }, []);

    const refreshStudentData = useCallback(async (childId = '') => {
        const childMode = Boolean(childId);
        const prefix = childMode
            ? `/profile/children/${encodeURIComponent(childId)}`
            : '/profile';

        const requests = childMode
            ? [
                api(`${prefix}/courses`),
                api(`/progress/children/${encodeURIComponent(childId)}`),
                api(`/assignments/children/${encodeURIComponent(childId)}/attempts`),
                api(`${prefix}/schedule`),
                api(`${prefix}/adaptive-schedule`),
            ]
            : [
                api('/profile/my-courses'),
                api('/progress/my'),
                api('/progress/my/summary'),
                api('/assignments/attempts/my'),
                api('/profile/schedule'),
                api('/profile/adaptive-schedule'),
            ];

        // Не скрываю ошибки запросов: иначе кабинет выглядит пустым, хотя API недоступен.
        const results = await Promise.all(requests);
        const attemptsData = results[childMode ? 2 : 3];
        const normalizedAttempts = normalizeArray(attemptsData);

        setAttempts(normalizedAttempts);
        const restoredAnswers = restoreAssignmentAnswersFromAttempts(normalizedAttempts);

        setAssignmentAnswers(previous => ({
            ...previous,
            ...restoredAnswers.assignmentAnswers,
        }));
        setMatchingAnswers(previous => ({
            ...previous,
            ...restoredAnswers.matchingAnswers,
        }));
        setHandwritingUrls(previous => ({
            ...previous,
            ...restoredAnswers.handwritingUrls,
        }));

        if (childMode) {
            const [courseData, progressData, , scheduleData, planData] = results;

            setCourses(normalizeArray(courseData));
            setProgress(normalizeArray(progressData));
            setSummary({});
            setSchedule(normalizeArray(scheduleData));
            setAdaptivePlan(normalizeArray(planData));
        } else {
            const [courseData, progressData, summaryData, , scheduleData, planData] = results;

            setCourses(normalizeArray(courseData));
            setProgress(normalizeArray(progressData));
            setSummary(summaryData || {});
            setSchedule(normalizeArray(scheduleData));
            setAdaptivePlan(normalizeArray(planData));

            try {
                await refreshSchedulePreferences();
            } catch (preferencesError) {
                setError(
                    `Не удалось загрузить настройки расписания: ${preferencesError.message}`
                );
            }
        }

        try {
            const recommendationPath = childMode
                ? `${prefix}/next-course`
                : '/profile/next-course';

            const recommendation = await api(recommendationPath);
            setNextCourse(recommendation || null);
        } catch (recommendationError) {
            setNextCourse(null);
            setError(
                `Данные кабинета загружены, но рекомендацию курса получить не удалось: ${recommendationError.message}`
            );
        }
    }, [refreshSchedulePreferences]);

    const refreshChildren = useCallback(async () => {
        try {
            const result = await api('/profile/children');
            const list = normalizeArray(result);
            const preferredChildId = sessionStorage.getItem('edupath_parent_selected_child');

            setChildren(list);

            setSelectedChildId(current => {
                if (preferredChildId && list.some(child =>
                    String(child?.id) === String(preferredChildId)
                )) {
                    sessionStorage.removeItem('edupath_parent_selected_child');
                    return String(preferredChildId);
                }

                if (current && list.some(child =>
                    String(child?.id) === String(current)
                )) {
                    return current;
                }

                return list[0]?.id != null ? String(list[0].id) : '';
            });

            return list;
        } catch (childrenError) {
            setChildren([]);
            setSelectedChildId('');
            throw childrenError;
        }
    }, []);

    const loadCabinet = useCallback(async () => {
        try {
            const currentProfile = await refreshProfile();

            if (currentProfile?.role === 'PARENT') {
                const list = await refreshChildren();

                if (list.length === 0) {
                    setCourses([]);
                    setProgress([]);
                    setSummary({});
                    setAttempts([]);
                    setSchedule([]);
                    setAdaptivePlan([]);
                    setNextCourse(null);
                }
            } else {
                // Загружаю персональные данные ученика.
                await refreshStudentData();
            }
        } catch (loadError) {
            setError(loadError.message || 'Не удалось загрузить личный кабинет.');

            if (!readToken()) {
                navigate('/login');
            }
        } finally {
            setLoading(false);
        }
    }, [navigate, refreshChildren, refreshProfile, refreshStudentData]);

    useEffect(() => {
        if (!readToken()) {
            navigate('/login');
            return;
        }

        let cancelled = false;

        Promise.resolve().then(() => {
            if (!cancelled) {
                return loadCabinet();
            }
        });

        return () => {
            cancelled = true;
        };
    }, [loadCabinet, navigate]);

    useEffect(() => {
        if (!isParent || !selectedChildId) return;

        let cancelled = false;

        async function loadChild() {
            setLoading(true);
            setError('');

            try {
                const childId = String(selectedChildId);
                const prefix = `/profile/children/${encodeURIComponent(childId)}`;

                const results = await Promise.all([
                    api(`${prefix}/courses`),
                    api(`/progress/children/${encodeURIComponent(childId)}`),
                    api(`/assignments/children/${encodeURIComponent(childId)}/attempts`),
                    api(`${prefix}/schedule`),
                    api(`${prefix}/adaptive-schedule`),
                ]);

                if (cancelled) return;

                setCourses(normalizeArray(results[0]));
                setProgress(normalizeArray(results[1]));
                setSummary({});
                setAttempts(normalizeArray(results[2]));
                setSchedule(normalizeArray(results[3]));
                setAdaptivePlan(normalizeArray(results[4]));

                try {
                    const recommendation = await api(`${prefix}/next-course`);

                    if (!cancelled) {
                        setNextCourse(recommendation || null);
                    }
                } catch (recommendationError) {
                    if (!cancelled) {
                        setNextCourse(null);
                        setError(
                            `Данные ученика загружены, но рекомендацию курса получить не удалось: ${recommendationError.message}`
                        );
                    }
                }
            } catch (loadError) {
                if (!cancelled) {
                    setError(loadError.message || 'Не удалось загрузить данные ученика.');
                }
            } finally {
                if (!cancelled) setLoading(false);
            }
        }

        loadChild();

        return () => {
            cancelled = true;
        };
    }, [isParent, selectedChildId]);

    const openPage = useCallback((nextPage) => {
        setMobileMenuOpen(false);
        setPage(nextPage);
        setNotice('');
        setError('');
    }, []);

    const openLesson = useCallback(async (
        lesson,
        courseId = selectedCourseId,
        knownLessons = lessons
    ) => {
        const lessonId = getLessonId(lesson);

        if (lessonId == null) {
            setError('У урока отсутствует идентификатор.');
            return;
        }

        setSelectedLessonId(String(lessonId));
        setSelectedCourseId(String(
            courseId ?? lesson?.courseId ?? lesson?.course?.id ?? ''
        ));
        setLessonLoading(true);
        setError('');
        setNotice('');
        setLessonMaterials([]);

        try {
            const assignmentData = await api(
                `/lessons/${encodeURIComponent(lessonId)}/assignments`
            );

            setAssignments(normalizeArray(assignmentData));

            if (!knownLessons.length) {
                setLessons([lesson]);
            }
        } catch (loadError) {
            setAssignments([]);
            setError(loadError.message || 'Не удалось загрузить задания урока.');
        }

        // Загружаю список материалов урока по защищённому API.
        try {
            const materialData = await api(
                `/lessons/${encodeURIComponent(lessonId)}/materials`
            );

            setLessonMaterials(normalizeArray(materialData));
        } catch (materialError) {
            setLessonMaterials([]);
            setError(
                materialError.message
                || 'Не удалось загрузить материалы урока.'
            );
        } finally {
            setLessonLoading(false);
        }
    }, [lessons, selectedCourseId]);

    const openCourse = useCallback(async (course) => {
        const courseId = getCourseId(course);

        if (courseId == null) {
            setError('У курса отсутствует идентификатор.');
            return;
        }

        setSelectedCourseId(String(courseId));
        setSelectedLessonId('');
        setPage('path');
        setLessonLoading(true);
        setError('');
        setNotice('');

        try {
            const result = await api(
                `/courses/${encodeURIComponent(courseId)}/lessons`
            );

            const list = normalizeArray(result);

            setLessons(list);

            const nextLesson = list.find(
                lesson => String(getLessonId(lesson)) === String(course?.resumeLessonId)
            ) || list.find(
                lesson => !completedLessonIds.has(String(getLessonId(lesson)))
            ) || list[0];

            if (nextLesson) {
                await openLesson(nextLesson, courseId, list);
            } else {
                setAssignments([]);
            }
        } catch (loadError) {
            setLessons([]);
            setAssignments([]);
            setError(loadError.message || 'Не удалось загрузить уроки курса.');
        } finally {
            setLessonLoading(false);
        }
    }, [completedLessonIds, openLesson]);

    const openScheduledLesson = useCallback(async (item) => {
        const lessonId = item?.lessonId ?? item?.lesson?.id;
        const courseId = item?.courseId ?? item?.course?.id;

        if (lessonId == null) {
            setError('В этом пункте расписания не указан урок.');
            return;
        }

        setPage('path');
        setError('');
        setNotice('');
        setLessonLoading(true);

        try {
            let lesson = item?.lesson && String(getLessonId(item.lesson)) === String(lessonId)
                ? item.lesson
                : null;

            let courseLessons = [];

            if (courseId != null) {
                setSelectedCourseId(String(courseId));

                const lessonResult = await api(
                    `/courses/${encodeURIComponent(courseId)}/lessons`
                );

                courseLessons = normalizeArray(lessonResult);
                setLessons(courseLessons);

                lesson = courseLessons.find(value =>
                    String(getLessonId(value)) === String(lessonId)
                ) || lesson;
            }

            if (!lesson || getLessonId(lesson) == null) {
                throw new Error(
                    'Урок из расписания не найден в списке уроков курса. Проверь courseId и lessonId в данных расписания.'
                );
            }

            await openLesson(
                lesson,
                courseId ?? lesson?.courseId ?? lesson?.course?.id ?? '',
                courseLessons
            );
        } catch (openError) {
            setAssignments([]);
            setError(openError.message || 'Не удалось открыть урок из расписания.');
        } finally {
            setLessonLoading(false);
        }
    }, [openLesson]);

    // Восстанавливаю выбранный курс и урок после обновления страницы.
    useEffect(() => {
        if (
            restoredPathRef.current
            || page !== 'path'
            || !selectedCourseId
            || !courses.length
            || lessons.length
        ) {
            return;
        }

        const courseExists = courses.some(
            course => String(getCourseId(course)) === String(selectedCourseId)
        );

        if (!courseExists) {
            return;
        }

        restoredPathRef.current = true;
        let cancelled = false;

        async function restoreCourse() {
            setLessonLoading(true);

            try {
                const result = await api(
                    `/courses/${encodeURIComponent(selectedCourseId)}/lessons`
                );

                if (cancelled) return;

                const list = normalizeArray(result);
                setLessons(list);

                const restoredCourse = courses.find(
                    item => String(getCourseId(item)) === String(selectedCourseId)
                );

                const lesson = list.find(
                    item => String(getLessonId(item)) === String(selectedLessonId)
                ) || list.find(
                    item => String(getLessonId(item)) === String(restoredCourse?.resumeLessonId)
                ) || list.find(
                    item => !completedLessonIds.has(String(getLessonId(item)))
                ) || list[0];

                if (lesson) {
                    await openLesson(lesson, selectedCourseId, list);
                } else {
                    setSelectedLessonId('');
                    setAssignments([]);
                }
            } catch (restoreError) {
                if (!cancelled) {
                    setError(
                        restoreError.message || 'Не удалось восстановить учебный путь.'
                    );
                }
            } finally {
                if (!cancelled) setLessonLoading(false);
            }
        }

        restoreCourse();

        return () => {
            cancelled = true;
        };
    }, [
        page,
        selectedCourseId,
        selectedLessonId,
        courses,
        lessons.length,
        completedLessonIds,
        openLesson,
    ]);

    // Сохраняю выбранные учеником дни, время и количество уроков в день.
    const saveSchedulePreferences = useCallback(async (event) => {
        event.preventDefault();

        if (isParent) {
            setError('Настройки расписания может менять только сам ученик.');
            return;
        }

        if (!schedulePreferences.days.length) {
            setError('Выбери хотя бы один день для занятий.');
            return;
        }

        setSavingSchedulePreferences(true);
        setError('');
        setNotice('');

        try {
            await api('/profile/schedule-preferences', {
                method: 'PUT',
                body: JSON.stringify({
                    days: schedulePreferences.days,
                    startTime: schedulePreferences.startTime,
                    lessonsPerDay: Number(schedulePreferences.lessonsPerDay),
                }),
            });

            await refreshStudentData();

            setNotice(
                'Настройки сохранены. Расписание обновлено с учётом выбранных дней и времени.'
            );
        } catch (saveError) {
            setError(
                saveError.message || 'Не удалось сохранить настройки расписания.'
            );
        } finally {
            setSavingSchedulePreferences(false);
        }
    }, [isParent, schedulePreferences, refreshStudentData]);

    const toggleScheduleDay = useCallback((day) => {
        setSchedulePreferences(previous => {
            const exists = previous.days.includes(day);

            return {
                ...previous,
                days: exists
                    ? previous.days.filter(value => value !== day)
                    : [...previous.days, day],
            };
        });
    }, []);

    const submitAssignment = useCallback(async (assignment) => {
        if (isParent) {
            setError('Родитель может просматривать работы, но отправлять ответы должен ученик из своего аккаунта.');
            return;
        }

        const assignmentId = getAssignmentId(assignment);

        if (assignmentId == null) {
            setError('У задания отсутствует идентификатор.');
            return;
        }

        const type = getAssignmentType(assignment);
        const rawAnswer = assignmentAnswers[assignmentId] ?? '';

        if (type === 'ESSAY' && String(rawAnswer).length > ESSAY_MAX_LENGTH) {
            setError(
                `Ответ превышает лимит ${ESSAY_MAX_LENGTH.toLocaleString('ru-RU')} символов. ` +
                'Сократи текст перед отправкой. Введённый ответ сохранён.'
            );
            return;
        }

        const payload = {};

        if (type === 'TEST') {
            const selected = Array.isArray(rawAnswer)
                ? rawAnswer
                : rawAnswer
                    ? [rawAnswer]
                    : [];

            if (!selected.length) {
                setError('Сначала выбери вариант ответа.');
                return;
            }

            payload.selectedOptionIds = selected.map(String);
        } else if (type === 'MATCHING') {
            const pairs = matchingAnswers[assignmentId] || {};

            if (!Object.keys(pairs).length) {
                setError('Сначала заполни сопоставления.');
                return;
            }

            payload.matchingPairs = pairs;
        } else if (type === 'HANDWRITING') {
            const imageUrl = handwritingUrls[assignmentId];

            if (!imageUrl?.trim()) {
                setError('Добавь ссылку на изображение выполненного задания.');
                return;
            }

            payload.handwritingImageUrl = imageUrl.trim();
        } else {
            if (!String(rawAnswer).trim()) {
                setError('Сначала введи ответ.');
                return;
            }

            payload.answer = String(rawAnswer).trim();
        }

        setSavingAnswerId(assignmentId);
        setError('');
        setNotice('');

        try {
            const result = await api(
                `/assignments/${encodeURIComponent(assignmentId)}/check`,
                {
                    method: 'POST',
                    body: JSON.stringify(payload),
                }
            );

            setFeedbackByAssignment(previous => ({
                ...previous,
                [assignmentId]: result,
            }));

            // Результат проверки показываю только в карточке задания,
            // чтобы не дублировать его общим уведомлением кабинета.
            setNotice('');

            await refreshStudentData(
                isParent ? String(selectedChildId) : ''
            );

            if (result?.nextLessonId != null && result?.correct) {
                const nextLesson = await api(
                    `/lessons/${encodeURIComponent(result.nextLessonId)}`
                );

                const nextCourseId = nextLesson?.courseId
                    ?? nextLesson?.course?.id
                    ?? selectedCourseId;

                let nextCourseLessons = lessons;

                if (String(nextCourseId) !== String(selectedCourseId)) {
                    const lessonResult = await api(
                        `/courses/${encodeURIComponent(nextCourseId)}/lessons`
                    );

                    nextCourseLessons = normalizeArray(lessonResult);
                    setLessons(nextCourseLessons);
                    setSelectedCourseId(String(nextCourseId));
                }

                await openLesson(nextLesson, nextCourseId, nextCourseLessons);

                setNotice(
                    result?.recommendation
                    || `Отлично! Открываю следующий урок: «${nextLesson?.title || 'Следующий урок'}».`
                );
            }
        } catch (submitError) {
            setError(submitError.message || 'Не удалось отправить ответ.');
        } finally {
            setSavingAnswerId(null);
        }
    }, [
        assignmentAnswers,
        handwritingUrls,
        isParent,
        matchingAnswers,
        refreshStudentData,
        selectedChildId,
        selectedCourseId,
        lessons,
        openLesson,
    ]);

    const areLessonAssignmentsCompleted = assignments.length === 0
        || assignments.every(assignment => {
            const assignmentId = String(getAssignmentId(assignment));
            return attempts.some(attempt =>
                String(attempt.assignmentId ?? attempt.assignment?.id) === assignmentId
                && (attempt.correct === true || attempt.isCorrect === true)
            );
        });

    const markLessonCompleted = useCallback(async () => {
        if (isParent) {
            setError('Родитель может просматривать прогресс, но не отмечать уроки ребёнка.');
            return;
        }

        if (!selectedLessonId) {
            setError('Сначала выбери урок.');
            return;
        }

        if (!areLessonAssignmentsCompleted) {
            setError('Сначала выполни все задания урока. Уже выполненные задания сохраняются.');
            return;
        }

        setError('');
        setNotice('');

        try {
            await api(
                `/progress/lessons/${encodeURIComponent(selectedLessonId)}`,
                {
                    method: 'POST',
                    body: JSON.stringify({
                        status: 'COMPLETED',
                        score: 0,
                    }),
                }
            );

            setNotice('Прогресс урока сохранён.');

            await refreshStudentData(
                isParent ? String(selectedChildId) : ''
            );
        } catch (saveError) {
            setError(saveError.message || 'Не удалось сохранить прогресс урока.');
        }
    }, [
        areLessonAssignmentsCompleted,
        isParent,
        refreshStudentData,
        selectedChildId,
        selectedLessonId,
    ]);

    const saveProfile = useCallback(async (event) => {
        event.preventDefault();
        setSavingProfile(true);
        setError('');
        setNotice('');

        try {
            const result = await api('/profile', {
                method: 'PUT',
                body: JSON.stringify({
                    fullName: profileForm.fullName.trim(),
                    phone: profileForm.phone.trim(),
                    telegramUsername: profileForm.telegramUsername
                        .trim()
                        .replace(/^@/, ''),
                    timeZone: profileForm.timeZone,
                }),
            });

            setProfile(result);

            setProfileForm({
                fullName: result?.fullName || '',
                phone: result?.phone || '',
                telegramUsername: result?.telegramUsername || '',
                timeZone: result?.timeZone || BROWSER_TIME_ZONE,
            });

            setNotice('Профиль сохранён.');
        } catch (saveError) {
            setError(saveError.message || 'Не удалось сохранить профиль.');
        } finally {
            setSavingProfile(false);
        }
    }, [profileForm]);

    const startChildRegistration = useCallback(() => {
        try {
            sessionStorage.setItem('edupath_parent_token', readToken() || '');
            sessionStorage.setItem(
                'edupath_parent_user',
                localStorage.getItem('edupath_user') || ''
            );
            navigate('/login?registerChild=1');
        } catch {
            setError('Не удалось открыть регистрацию ребёнка. Разрешите хранение данных в браузере и попробуйте ещё раз.');
        }
    }, [navigate]);

    const linkStudent = useCallback(async (event) => {
        event.preventDefault();
        setError('');
        setNotice('');

        if (!linkEmail.trim() || !linkPassword) {
            setError('Введи email и пароль ученика.');
            return;
        }

        try {
            const linkedStudent = await api('/profile/link-student', {
                method: 'POST',
                body: JSON.stringify({
                    studentEmail: linkEmail.trim(),
                    studentPassword: linkPassword,
                }),
            });

            setLinkEmail('');
            setLinkPassword('');
            if (linkedStudent?.id != null) {
                sessionStorage.setItem('edupath_parent_selected_child', String(linkedStudent.id));
            }
            await refreshChildren();

            setNotice('Ученик добавлен. Теперь можно открыть его кабинет и смотреть обучение.');
        } catch (linkError) {
            setError(linkError.message || 'Не удалось привязать ученика.');
        }
    }, [linkEmail, linkPassword, refreshChildren]);

    const logout = useCallback(() => {
        localStorage.removeItem('edupath_token');
        sessionStorage.removeItem('edupath_cabinet_page');
        sessionStorage.removeItem('edupath_cabinet_course');
        sessionStorage.removeItem('edupath_cabinet_lesson');
        navigate('/login');
    }, [navigate]);

    const renderAssignment = (assignment) => {
        const id = getAssignmentId(assignment);
        const type = getAssignmentType(assignment);

        const options = parseAssignmentList(
            assignment?.options ?? assignment?.optionsJson,
            'options'
        );

        const pairs = parseAssignmentList(
            assignment?.pairs ?? assignment?.pairsJson,
            'pairs'
        );

        const feedback = feedbackByAssignment[id];
        const savedAnswer = assignmentAnswers[id] ?? '';

        const assignmentAttempts = attempts.filter(attempt =>
            String(attempt.assignmentId ?? attempt.assignment?.id) === String(id)
        );
        const isAssignmentCompleted = assignmentAttempts.some(attempt =>
            attempt.correct === true || attempt.isCorrect === true
        );
        const isAwaitingReview = !isAssignmentCompleted && assignmentAttempts.some(attempt =>
            ['PENDING_REVIEW', 'IN_PROGRESS'].includes(
                String(attempt.reviewStatus || '').toUpperCase()
            )
        );
        const hasWrongAttempt = !isAssignmentCompleted && assignmentAttempts.some(attempt =>
            attempt.correct === false || attempt.isCorrect === false
        );

        return (
            <article className="panel cabinet-assignment" key={id}>
                <div className="cabinet-assignment-header">
                    <div>
                        <span className="section-kicker">
                            {type === 'TEST' ? 'ТЕСТ' : type === 'MATCHING'
                                ? 'СОПОСТАВЛЕНИЕ'
                                : type === 'HANDWRITING'
                                    ? 'ПИСЬМЕННАЯ РАБОТА'
                                    : type === 'ESSAY'
                                        ? 'РАЗВЁРНУТЫЙ ОТВЕТ'
                                        : type === 'FILE_UPLOAD'
                                            ? 'ФАЙЛ'
                                            : 'ЗАДАНИЕ'}
                        </span>

                        <h3>{assignment?.title || `Задание ${id}`}</h3>
                    </div>

                    {isAssignmentCompleted ? (
                        <span className="cabinet-assignment-status completed">
                            ✓ Выполнено
                        </span>
                    ) : isAwaitingReview ? (
                        <span className="cabinet-assignment-status pending">
                            На проверке
                        </span>
                    ) : hasWrongAttempt ? (
                        <span className="cabinet-assignment-status retry">
                            Нужно повторить
                        </span>

                    ) : null}
                    {assignment?.manualReviewRequired && !isAssignmentCompleted && !isAwaitingReview && (
                        <span className="cabinet-adaptive-badge review">
                            Проверяет преподаватель
                        </span>
                    )}
                </div>

                {assignment?.imageUrl && (
                    <img
                        className="cabinet-assignment-image"
                        src={lessonFileUrl(assignment.imageUrl)}
                        role="button"
                        tabIndex={0}
                        onClick={event => openImagePreview(event, 'Иллюстрация к заданию')}
                        onKeyDown={event => handleImagePreviewKeyDown(event, 'Иллюстрация к заданию')}
                        alt="Иллюстрация к заданию"
                    />
                )}

                {assignment?.description && (
                    <p>{assignment.description}</p>
                )}

                {assignment?.question && (
                    <p>{assignment.question}</p>
                )}

                {type === 'TEST' && (
                    <div className="cabinet-answer-options">
                        {options.length ? options.map((option, index) => {
                            const optionId = String(
                                option?.id ?? option?.optionId ?? index
                            );

                            const optionText = option?.text
                                ?? option?.title
                                ?? option?.value
                                ?? String(option);

                            const currentValues = Array.isArray(savedAnswer)
                                ? savedAnswer.map(String)
                                : savedAnswer
                                    ? [String(savedAnswer)]
                                    : [];

                            return (
                                <label className="cabinet-answer-option" key={optionId}>
                                    <input
                                        type="checkbox"
                                        checked={currentValues.includes(optionId)}
                                        onChange={event => {
                                            void markLessonStarted();

                                            const next = event.target.checked
                                                ? [...currentValues, optionId]
                                                : currentValues.filter(value => value !== optionId);

                                            setAssignmentAnswers(previous => ({
                                                ...previous,
                                                [id]: next,
                                            }));
                                        }}
                                    />

                                    <span className="cabinet-answer-option-content">
                                        {optionText}
                                        {option?.imageUrl && (
                                            <img
                                                className="cabinet-assignment-option-image"
                                                src={lessonFileUrl(option.imageUrl)}
                                                role="button"
                                                tabIndex={0}
                                                onClick={event => openImagePreview(event, 'Изображение варианта ответа')}
                                                onKeyDown={event => handleImagePreviewKeyDown(event, 'Изображение варианта ответа')}
                                                alt="Изображение варианта ответа"
                                            />
                                        )}
                                    </span>
                                </label>
                            );
                        }) : (
                            <p className="muted-copy">
                                Для этого теста пока не загружены варианты ответа.
                            </p>
                                                )}
                    </div>
                )}
                {type === 'MATCHING' && (() => {
                    const savedPairs = matchingAnswers[id] || {};
                    const selectedCardId = matchingSelected[id] || '';

                    const globalOptions = parseAssignmentList(
                        assignment?.rightOptions ?? assignment?.rightOptionsJson,
                        'rightOptions'
                    );

                    const optionSource = globalOptions.length
                        ? globalOptions
                        : pairs.flatMap(pair => {
                            const localOptions = parseAssignmentList(
                                pair?.options ?? pair?.rightOptions,
                                'options'
                            );

                            if (localOptions.length) return localOptions;

                            return [{
                                text: pair?.rightText ?? pair?.right ?? pair?.answer ?? '',
                                imageUrl: pair?.rightImageUrl ?? ''
                            }];
                        });

                    const cards = optionSource
                        .map((option, index) => {
                            const isObject = option !== null && typeof option === 'object';
                            const rawText = String(
                                isObject
                                    ? (option.text ?? option.title ?? option.value ?? option.right ?? '')
                                    : option
                            ).trim();
                            const text = /^(Элемент|Вариант)\s+\d+$/i.test(rawText)
                                ? ''
                                : rawText;

                            const imageUrl = isObject
                                ? (option.imageUrl ?? option.rightImageUrl ?? '')
                                : '';

                            const value = rawText || String(
                                isObject
                                    ? (option.id ?? imageUrl ?? `image-${index}`)
                                    : `image-${index}`
                            );

                            return {
                                id: `${index}-${value}`,
                                value,
                                text,
                                imageUrl
                            };
                        })
                        .filter(card => card.text || card.imageUrl)
                        .filter((card, index, list) =>
                            list.findIndex(item => item.value === card.value) === index
                        )
                        .sort((a, b) =>
                            matchingShuffleHash(`${matchingShuffleSeed}:card:${a.id}`)
                            - matchingShuffleHash(`${matchingShuffleSeed}:card:${b.id}`)
                        );

                    const assignCard = (pairId, card) => {
                        void markLessonStarted();

                        setMatchingAnswers(previous => {
                            const next = { ...(previous[id] || {}) };

                            Object.keys(next).forEach(key => {
                                if (key !== pairId && next[key] === card.value) {
                                    delete next[key];
                                }
                            });

                            next[pairId] = card.value;

                            return {
                                ...previous,
                                [id]: next
                            };
                        });

                        setMatchingSelected(previous => ({
                            ...previous,
                            [id]: ''
                        }));
                    };

                    const removeCard = pairId => {
                        void markLessonStarted();

                        setMatchingAnswers(previous => {
                            const next = { ...(previous[id] || {}) };
                            delete next[pairId];

                            return {
                                ...previous,
                                [id]: next
                            };
                        });
                    };

                    const handleSlotClick = pairId => {
                        const selectedCard = cards.find(card => card.id === selectedCardId);

                        if (selectedCard) {
                            assignCard(pairId, selectedCard);
                        } else if (savedPairs[pairId]) {
                            removeCard(pairId);
                        }
                    };

                    const handleDrop = (event, pairId) => {
                        event.preventDefault();

                        const droppedId = event.dataTransfer.getData('text/plain');
                        const droppedCard = cards.find(card => card.id === droppedId);

                        if (droppedCard) {
                            assignCard(pairId, droppedCard);
                        }
                    };

                                const shuffledPairs = pairs
                    .map((pair, index) => ({ pair, index }))
                    .sort((a, b) => {
                        const keyA = a.pair?.id ?? a.pair?.leftId
                            ?? a.pair?.left ?? a.pair?.leftText
                            ?? a.pair?.question ?? a.index;
                        const keyB = b.pair?.id ?? b.pair?.leftId
                            ?? b.pair?.left ?? b.pair?.leftText
                            ?? b.pair?.question ?? b.index;

                        return matchingShuffleHash(`${matchingShuffleSeed}:pair:${keyA}`)
                            - matchingShuffleHash(`${matchingShuffleSeed}:pair:${keyB}`);
                    });

                    return (
                        <div className="cabinet-matching-game">
                            <div className="cabinet-matching-instruction">
                                Нажми на карточку снизу, а затем на нужное поле.
                                Можно также перетаскивать карточки мышью.
                            </div>

                            <div className="cabinet-matching-board">

                {shuffledPairs.length ? shuffledPairs.map(({ pair, index }) => {
                                    const leftValue = String(
                                        pair?.left
                                        ?? pair?.leftText
                                        ?? pair?.question
                                        ?? ''
                                    );
                                    const leftText = /^(Элемент|Вариант)\s+\d+$/i.test(leftValue.trim())
                                        ? ''
                                        : leftValue;

                                    const pairId = leftValue
                                        || String(pair?.id ?? pair?.leftId ?? index);

                                    const assignedValue = savedPairs[pairId] || '';
                                    const assignedCard = cards.find(
                                        card => card.value === assignedValue
                                    );

                                    return (
                                        <div className="cabinet-matching-row" key={pairId}>
                                            <div className="cabinet-matching-side">

                                                <div className="cabinet-matching-prompt">
                                                    {leftText}

                                                    {pair?.leftImageUrl && (
                                                        <img
                                                            className="cabinet-assignment-option-image"
                                                            src={lessonFileUrl(pair.leftImageUrl)}
                                                            role="button"
                                                            tabIndex={0}
                                                            onClick={event => openImagePreview(event, 'Изображение элемента')}
                                                            onKeyDown={event => handleImagePreviewKeyDown(event, 'Изображение элемента')}
                                                            alt="Изображение элемента"
                                                        />
                                                    )}
                                                </div>
                                            </div>

                                            <button
                                                type="button"
                                                className={`cabinet-matching-slot ${assignedValue ? 'is-filled' : ''} ${selectedCardId ? 'is-target' : ''}`}
                                                onClick={() => handleSlotClick(pairId)}
                                                onDragOver={event => event.preventDefault()}
                                                onDrop={event => handleDrop(event, pairId)}
                                                aria-label="Поле ответа. Нажми, чтобы установить или убрать ответ"
                                            >
                                                {assignedCard ? (
                                                    <span className="cabinet-matching-assigned">
                                                        {assignedCard.imageUrl && (
                                                            <img
                                                                src={lessonFileUrl(assignedCard.imageUrl)}
                                                                role="button"
                                                                tabIndex={0}
                                                                onClick={event => openImagePreview(event, 'Выбранное изображение')}
                                                                onKeyDown={event => handleImagePreviewKeyDown(event, 'Выбранное изображение')}
                                                                alt=""
                                                            />
                                                        )}
                                                        <span>{assignedCard.text || 'Изображение'}</span>
                                                        <span className="cabinet-matching-remove">×</span>
                                                    </span>
                                                ) : assignedValue ? (
                                                    <span>{assignedValue} <span className="cabinet-matching-remove">×</span></span>
                                                ) : (
                                                    <span className="cabinet-matching-placeholder">
                                                        {selectedCardId
                                                            ? 'Нажми, чтобы поместить ответ'
                                                            : 'Перетащи ответ сюда или выбери его'}
                                                    </span>
                                                )}
                                            </button>
                                        </div>
                                    );
                                }) : (
                                    <p className="muted-copy">
                                        Для этого задания пока не загружены пары.
                                    </p>
                                )}
                            </div>

                            <div className="cabinet-matching-tray">


                                <div className="cabinet-matching-cards">
                                    {cards.map(card => {
                                        const isUsed = Object.values(savedPairs).includes(card.value);
                                        const isSelected = selectedCardId === card.id;

                                        return (
                                            <button
                                                type="button"
                                                key={card.id}
                                                draggable
                                                className={`cabinet-matching-card ${isSelected ? 'is-selected' : ''} ${isUsed ? 'is-used' : ''}`}
                                                onClick={() => setMatchingSelected(previous => ({
                                                    ...previous,
                                                    [id]: previous[id] === card.id ? '' : card.id
                                                }))}
                                                onDragStart={event => {
                                                    event.dataTransfer.setData('text/plain', card.id);
                                                    event.dataTransfer.effectAllowed = 'move';
                                                }}
                                                aria-pressed={isSelected}
                                            >
                                                {card.imageUrl && (
                                                    <img
                                                        src={lessonFileUrl(card.imageUrl)}
                                                        role="button"
                                                        tabIndex={0}
                                                        onClick={event => openImagePreview(event, 'Изображение варианта')}
                                                        onKeyDown={event => handleImagePreviewKeyDown(event, 'Изображение варианта')}
                                                        alt=""
                                                    />
                                                )}
                                                {card.text && <span>{card.text}</span>}
                                                {isUsed && (
                                                    <span className="cabinet-matching-used-mark">
                                                        ✓
                                                    </span>
                                                )}
                                            </button>
                                        );
                                    })}

                                    {!cards.length && (
                                        <p className="muted-copy">
                                            Варианты ответов пока не загружены.
                                        </p>
                                    )}
                                </div>

                                <div className="cabinet-matching-hint">
                                    Нажми на заполненное поле, чтобы убрать ответ.
                                    Чтобы заменить его, сначала выбери другую карточку.
                                </div>
                            </div>
                        </div>
                    );
                })()}

                {type === 'HANDWRITING' && (
                    <label className="cabinet-field">
                        <span>Ссылка на изображение выполненной работы</span>

                        <input
                            type="url"
                            value={handwritingUrls[id] || ''}
                            onChange={event => {
                                void markLessonStarted();
                                setHandwritingUrls(previous => ({
                                    ...previous,
                                    [id]: event.target.value,
                                }));
                            }}
                            placeholder="https://..."
                        />
                    </label>
                )}

                {(type === 'TEXT' || type === 'ESSAY' || type === 'FILE_UPLOAD') && (
                    <label className="cabinet-field">
                        <span>
                            {type === 'FILE_UPLOAD'
                                ? 'Ссылка на файл'
                                : 'Твой ответ'}
                        </span>

                        <textarea
                            rows={type === 'ESSAY' ? 5 : 3}
                            value={savedAnswer}
                            onChange={event => {
                                void markLessonStarted();
                                setAssignmentAnswers(previous => ({
                                    ...previous,
                                    [id]: event.target.value,
                                }));
                            }}
                            placeholder={
                                type === 'FILE_UPLOAD'
                                    ? 'Вставь ссылку на загруженный файл'
                                    : 'Введи ответ здесь...'
                            }
                        />

                        {type === 'ESSAY' && (
                            <span
                                className={`cabinet-essay-counter${
                                    savedAnswer.length > ESSAY_MAX_LENGTH ? ' exceeded' : ''
                                }`}
                                aria-live="polite"
                            >
                                {savedAnswer.length.toLocaleString('ru-RU')} / {ESSAY_MAX_LENGTH.toLocaleString('ru-RU')} символов
                            </span>
                        )}
                    </label>
                )}

                {['FILE_UPLOAD', 'HANDWRITING'].includes(type) && !isParent && (
                    <StudentSubmissionFileUpload
                        assignmentId={id}
                        onUploaded={fileUrl => {
                            void markLessonStarted();

                            if (type === 'HANDWRITING') {
                                setHandwritingUrls(previous => ({
                                    ...previous,
                                    [id]: fileUrl,
                                }));
                            } else {
                                setAssignmentAnswers(previous => ({
                                    ...previous,
                                    [id]: fileUrl,
                                }));
                            }
                        }}
                    />
                )}

                {assignment?.downloadUrl && (
                    <p>
                        <button
                            type="button"
                            className="secondary-button"
                            onClick={() => downloadPrivateFile(
                                assignment.downloadUrl,
                                assignment.fileName
                            ).catch(downloadError => {
                                setError(
                                    downloadError.message
                                    || 'Не удалось скачать материал задания.'
                                );
                            })}
                        >
                            📎 {assignment.fileName || 'Открыть материал к заданию'}
                        </button>
                    </p>
                )}

                {Array.isArray(assignment?.files) && assignment.files.map(file => (
                    <p key={file.id}>
                        <button
                            type="button"
                            className="secondary-button"
                            onClick={() => downloadPrivateFile(
                                file.downloadUrl,
                                file.fileName
                            ).catch(downloadError => {
                                setError(
                                    downloadError.message
                                    || 'Не удалось скачать файл задания.'
                                );
                            })}
                        >
                            📎 {file.fileName || 'Скачать файл задания'}
                        </button>
                    </p>
                ))}

                <button
                    type="button"
                    className="primary-button"
                    disabled={isParent || savingAnswerId === id || isAssignmentCompleted || isAwaitingReview}
                    onClick={() => submitAssignment(assignment)}
                >
                    {isParent
                        ? 'Выполнить задание может ученик'
                        : isAssignmentCompleted
                            ? 'Задание выполнено'
                            : isAwaitingReview
                                ? 'Ожидает проверки'
                                : savingAnswerId === id
                                    ? 'Отправляем…'
                                    : 'Отправить ответ'}
                </button>

                {feedback && (
                    <div className={`cabinet-answer-feedback ${feedback.correct ? 'correct' : ''}`}>
                        <strong>
                            {feedback.awaitingReview
                                ? 'Ответ отправлен на проверку'
                                : feedback.correct
                                    ? 'Правильно!'
                                    : 'Неверно'}
                        </strong>

                        {feedback.recommendation && <p>{feedback.recommendation}</p>}
                        {feedback.teacherFeedback && <p>{feedback.teacherFeedback}</p>}
                    </div>
                )}

                {isAssignmentCompleted && !feedback && (
                    <div className="cabinet-answer-feedback correct">
                        <strong>Это задание уже выполнено.</strong>
                        <p>Результат сохранён. Переходи к следующему заданию.</p>
                    </div>
                )}

                {hasWrongAttempt && !isAwaitingReview && !feedback && (
                    <div className="cabinet-answer-feedback">
                        <strong>Попробуй ещё раз</strong>
                        <p>Пересмотри материал урока и попробуй выполнить это задание ещё раз.</p>
                    </div>
                )}
            </article>
        );
    };

    const renderHome = () => (
        <>
            <section className="cabinet-welcome panel">
                <div>
                    <span className="section-kicker">
                        {isParent ? 'СЕМЕЙНОЕ ОБРАЗОВАНИЕ' : 'ТВОЙ УЧЕБНЫЙ ПРОГРЕСС'}
                    </span>

                    <h1>
                        {isParent
                            ? `Здравствуйте, ${profile?.fullName?.trim().split(/\s+/)[1] || profile?.fullName?.trim().split(/\s+/)[0] || 'родитель'}!`
                            : `Привет, ${profile?.fullName?.trim().split(/\s+/)[1] || profile?.fullName?.trim().split(/\s+/)[0] || 'ученик'}!`}
                    </h1>

                    <p>
                        {isParent
                            ? `Здесь Вы можете следить за успехами ${selectedChild?.fullName || 'ребёнка'}, просматривать результаты обучения и комментарии преподавателей.`
                            : 'Продолжай обучение в своём темпе. Мы подскажем следующий шаг.'}
                    </p>
                </div>

                <div className="cabinet-welcome-mark" aria-hidden="true">
                    <img src="/images/corgi.png" alt="" />
                </div>
            </section>

            {!isParent && nextCourse?.lessonTitle && (
                <section className="section-block">
                    <article className="panel cabinet-next-step">
                        <div>
                            <span className="section-kicker">ТВОЙ СЛЕДУЮЩИЙ ШАГ</span>
                            <h2>{nextCourse.lessonTitle}</h2>
                            <p>{nextCourse.courseTitle}</p>
                            <p className="muted-copy">
                                {nextCourse.reason || 'Следующий урок по учебному пути'}
                            </p>
                            <button
                                type="button"
                                className="primary-button"
                                onClick={() => {
                                    const course = activeCourses.find(
                                        item => String(getCourseId(item)) === String(nextCourse.courseId)
                                    ) || { id: nextCourse.courseId };

                                    openCourse(course);
                                }}
                            >
                                {nextCourse.type === 'REVIEW'
                                    ? 'Повторить материал →'
                                    : nextCourse.type === 'CONTINUE'
                                        ? 'Продолжить урок →'
                                        : 'Начать урок →'}
                            </button>
                        </div>
                        <span aria-hidden="true">🚀</span>
                    </article>
                </section>
            )}

            {!isParent && (
                <>
                    <GamificationWidget />
                    <StudentAchievements />
                </>
            )}

            {isParent && (
                <section className="cabinet-stats-grid">
                    <article className="panel cabinet-stat-card">
                        <span>Курсы ребёнка</span>
                        <strong>{activeCourses.length}</strong>
                    </article>

                    <article className="panel cabinet-stat-card">
                        <span>Прогресс</span>
                        <strong>{overallProgress}%</strong>
                        <ProgressBar value={overallProgress} />
                    </article>

                    <article className="panel cabinet-stat-card">
                        <span>Завершено уроков</span>
                        <strong>{completedCount}</strong>
                    </article>
                </section>
            )}

            {(
                <section className="section-block cabinet-home-courses">
                    <div className="section-heading">
                        <div>
                            <span className="section-kicker">ОБУЧЕНИЕ</span>
                            <h2>{isParent ? 'Курсы ребёнка' : 'Твои курсы'}</h2>
                        </div>

                        {!isParent && (
                            <button
                                type="button"
                                className="text-button"
                                onClick={() => openPage('path')}
                            >
                                Открыть учебный путь →
                            </button>
                        )}
                    </div>

                    {activeCourses.length ? (
                        <div className="cabinet-course-grid">
                            {activeCourses.map(course => (
                                <article
                                    className={`panel cabinet-course-card${isParent ? ' cabinet-course-card-parent' : ' cabinet-course-card-student'}`}
                                    key={getCourseId(course)}
                                >

                                    <div className="cabinet-course-content">
                                        <h3>{course?.title || 'Курс'}</h3>
    
                                        {isParent ? (
                                            <>
                                                <div className="cabinet-course-progress-label">
                                                    <span>Прогресс</span>
                                                    <strong>{getCourseProgress(course)}%</strong>
                                                </div>
                                                <ProgressBar value={getCourseProgress(course)} />
                                            </>
                                        ) : (
                                            <>
                                                <p className="cabinet-course-progress-text">
                                                    <strong>Прогресс {getCourseProgress(course)}%</strong>
                                                </p>
                                                <ProgressBar value={getCourseProgress(course)} />
                                            </>
                                        )}

                                        {!isParent && course?.resumeLessonTitle && (
                                            <p className="cabinet-next-lesson">
                                                {course.resumeLessonStarted
                                                    ? 'Продолжить урок: '
                                                    : 'Следующий урок: '}
                                                {course.resumeLessonTitle}
                                            </p>
                                        )}
                                        {!isParent
                                            && Number(course?.totalLessons) > 0
                                            && Number(course?.completedLessons) >= Number(course?.totalLessons)
                                            && (
                                                <p className="cabinet-next-lesson">
                                                    Все уроки пройдены!
                                                </p>
                                            )}
                                        {isParent && course?.nextLessonTitle && (
                                            <p className="cabinet-next-lesson">
                                                Ближайший незавершённый урок: {course.nextLessonTitle}
                                            </p>
                                        )}

                                        {!isParent && (
                                            <button
                                                type="button"
                                                className="primary-button"
                                                onClick={() => openCourse(course)}
                                            >
                                                Продолжить →
                                            </button>
                                        )}
                                    </div>
                                </article>
                            ))}
                        </div>
                    ) : (
                        <EmptyState
                            title={isParent ? 'У ребёнка пока нет активных курсов' : 'Пока нет активных курсов'}
                            text={isParent
                                ? 'Когда ученику откроют доступ к курсу, информация появится здесь.'
                                : 'Выбери курс в каталоге, чтобы начать обучение.'}
                            action={!isParent ? (
                                <button
                                    className="secondary-button"
                                    type="button"
                                    onClick={() => navigate('/courses')}
                                >
                                    Перейти в каталог
                                </button>
                            ) : null}
                        />
                    )}
                </section>
            )}

        </>
    );

    const renderCourses = () => (
        <section className="section-block">
            <div className="section-heading">
                <div>
                    <span className="section-kicker">ОБУЧЕНИЕ</span>
                    <h1>{isParent ? 'Курсы ребёнка' : 'Мои курсы'}</h1>
                    <p className="muted-copy">Твой прогресс и доступ к каждому курсу.</p>
                </div>
            </div>

            {courses.length ? (
                <div className="cabinet-course-grid">
                    {courses.map(course => {
                        const available = course?.available !== false
                            && course?.enabled !== false;

                        return (
                            <article className="panel cabinet-course-card" key={getCourseId(course)}>

                                <div className="cabinet-course-content">
                                    <h3>{course?.title || 'Курс'}</h3>
                                    <p>{course?.description || ''}</p>

                                    <div className="cabinet-course-progress-label">
                                        <span>Прогресс</span>
                                        <strong>{getCourseProgress(course)}%</strong>
                                    </div>

                                    <ProgressBar value={getCourseProgress(course)} />

                                    <p className="muted-copy">
                                        Завершено: {course?.completedLessons ?? 0}
                                        {' / '}
                                        {course?.totalLessons ?? 0} уроков
                                    </p>

                                    {course?.accessUntil && (
                                        <p className="muted-copy">
                                            Доступ до: {formatDate(course.accessUntil)}
                                        </p>
                                    )}

                                    {!available ? (
                                        <div className="cabinet-access-closed">
                                            Доступ закрыт
                                        </div>
                                    ) : (
                                        <button
                                            type="button"
                                            className="primary-button"
                                            onClick={() => openCourse(course)}
                                        >
                                            Перейти к урокам →
                                        </button>
                                    )}
                                </div>
                            </article>
                        );
                    })}
                </div>
            ) : (
                <EmptyState
                    title="Курсы не найдены"
                    text="Курсы появятся здесь, когда пользователю будет выдан доступ."
                />
            )}
        </section>
    );

    const renderProgress = () => (
        <section className="section-block">
            <div className="section-heading">
                <div>
                    <span className="section-kicker">РЕЗУЛЬТАТЫ ОБУЧЕНИЯ</span>
                    <h1>Успеваемость</h1>
                    <p className="muted-copy">
                        Здесь собраны общий прогресс и результаты по каждому курсу.
                    </p>
                </div>
            </div>

            <div className="cabinet-course-grid">
                <article className="panel">
                    <span className="section-kicker">ОБЩИЙ ПРОГРЕСС</span>
                    <h2>{overallProgress}%</h2>
                    <ProgressBar value={overallProgress} />
                    <p className="muted-copy">
                        Завершено уроков: {completedCount} из {totalLessons}
                    </p>
                </article>

                <article className="panel">
                    <span className="section-kicker">МОИ КУРСЫ</span>
                    <h2>{activeCourses.length}</h2>
                    <p className="muted-copy">Доступных курсов</p>
                </article>

                <article className="panel">
                    <span className="section-kicker">ПОПЫТКИ</span>
                    <h2>{attempts.length}</h2>
                    <p className="muted-copy">Ответов на задания</p>
                </article>
            </div>

            <article className="panel" style={{ marginTop: 20 }}>
                <h2>Прогресс по курсам</h2>

                {courses.length ? courses.map(course => {
                    const courseId = getCourseId(course);
                    const courseProgress = Number(
                        course.progressPercent ?? course.progress ?? 0
                    );

                    return (
                        <div key={courseId} style={{ marginTop: 18 }}>
                            <div className="section-heading">
                                <strong>{course.title || 'Курс'}</strong>
                                <span>
                                    {Math.max(0, Math.min(100, courseProgress))}%
                                </span>
                            </div>

                            <ProgressBar
                                value={Math.max(0, Math.min(100, courseProgress))}
                            />

                            <p className="muted-copy">
                                {course.completedLessons ?? 0} из {course.totalLessons ?? 0} уроков завершено
                            </p>
                        </div>
                    );
                }) : (
                    <EmptyState
                        title="Курсов пока нет"
                        text="Когда появятся доступные курсы, прогресс отобразится здесь."
                    />
                )}
            </article>
        </section>
    );

    const renderTracker = () => (
        <section className="section-block">
            <div className="section-heading">
                <div>
                    <span className="section-kicker">ТВОЯ РЕГУЛЯРНОСТЬ</span>
                    <h1>Трекер обучения</h1>
                    <p className="muted-copy">
                        Следи за выполненными уроками, попытками и ближайшими шагами.
                    </p>
                </div>

                <button
                    type="button"
                    className="secondary-button"
                    onClick={() => openPage('schedule')}
                >
                    Открыть расписание →
                </button>
            </div>

            <div className="cabinet-course-grid">
                <article className="panel">
                    <span className="section-kicker">УРОКИ</span>
                    <h2>{completedCount}</h2>
                    <p className="muted-copy">Завершено</p>
                </article>

                <article className="panel">
                    <span className="section-kicker">ЗАДАНИЯ</span>
                    <h2>{attempts.length}</h2>
                    <p className="muted-copy">Всего попыток</p>
                </article>

                <article className="panel">
                    <span className="section-kicker">ПЛАН</span>
                    <h2>{adaptivePlan.length}</h2>
                    <p className="muted-copy">Шагов в адаптивном плане</p>
                </article>
            </div>

            <article className="panel" style={{ marginTop: 20 }}>
                <h2>Последние попытки</h2>

                {attempts.length ? (
                    <div className="cabinet-schedule-list">
                        {[...attempts]
                            .sort((a, b) =>
                                new Date(b.attemptedAt || 0) - new Date(a.attemptedAt || 0)
                            )
                            .slice(0, 10)
                            .map((attempt, index) => (
                                <div
                                    className="cabinet-adaptive-row"
                                    key={attempt.id ?? index}
                                >
                                    <div className="cabinet-row-main">
                                        <strong>
                                            {attempt.assignmentTitle
                                                || attempt.title
                                                || `Задание ${index + 1}`}
                                        </strong>

                                        <p>{attempt.courseTitle || 'Учебный курс'}</p>

                                        <small>
                                            {attempt.attemptedAt
                                                ? new Date(attempt.attemptedAt).toLocaleString('ru-RU')
                                                : 'Дата не указана'}
                                        </small>
                                    </div>

                                    <div className="cabinet-row-time">
                                        {attempt.isCorrect === true || attempt.correct === true
                                            ? 'Верно'
                                            : attempt.isCorrect === false || attempt.correct === false
                                                ? 'Есть ошибки'
                                                : 'Ответ отправлен'}
                                    </div>
                                </div>
                            ))}
                    </div>
                ) : (
                    <EmptyState
                        title="Попыток пока нет"
                        text="После выполнения заданий история появится здесь."
                    />
                )}
            </article>
        </section>
    );

    const renderPath = () => {
        if (!selectedCourse) {
            return (
                <section className="section-block cabinet-path-select">
                    <div className="section-heading">
                        <div>
                            <span className="section-kicker">ТВОЙ МАРШРУТ</span>
                            <h1>Учебный путь</h1>
                            <p className="muted-copy">
                                Выбери курс — система предложит следующий незавершённый урок.
                            </p>
                        </div>
                    </div>

                    <article className="panel cabinet-path-catalog-callout">
                        <div>
                            <span className="section-kicker">КАТАЛОГ КУРСОВ</span>
                            <h2>Выбери направление для обучения</h2>
                            <p>Пройди диагностику, и мы поможем подобрать подходящий курс.</p>
                        </div>
                        <div className="cabinet-path-catalog-actions">
                            <button type="button" className="primary-button" onClick={() => navigate('/courses')}>
                                Открыть каталог →
                            </button>
                            <button type="button" className="secondary-button" onClick={() => openPage('diagnostic')}>
                                Пройти диагностику
                            </button>
                        </div>
                    </article>

                    {courses.length ? (
                        <div className="cabinet-course-grid cabinet-path-grid">
                            {courses.map(course => (
                                <article
                                    className="panel cabinet-course-card cabinet-path-card"
                                    key={getCourseId(course)}
                                >
                                    <div className="cabinet-course-content cabinet-path-content">
                                        <h3>{course?.title || 'Курс'}</h3>
                                        

                                        <button
                                            type="button"
                                            className="primary-button"
                                            onClick={() => openCourse(course)}
                                        >
                                            Приступить к обучению →
                                        </button>
                                    </div>
                                </article>
                            ))}
                        </div>
                    ) : (
                        <EmptyState
                            title="Нет доступных курсов"
                            text="Сначала нужен активный доступ хотя бы к одному курсу."
                        />
                    )}
                </section>
            );
        }

        return (
            <section className="section-block">
                <div className="section-heading">
                    <div>
                        <span className="section-kicker">ТВОЙ МАРШРУТ</span>
                        <h1>{selectedCourse?.title || 'Учебный путь'}</h1>
                        <p className="muted-copy">
                            Иди последовательно. Если возникают ошибки, возвращайся к материалу и повторяй попытку.
                        </p>
                    </div>

                    <button
                        type="button"
                        className="secondary-button"
                        onClick={() => {
                            setSelectedCourseId('');
                            setSelectedLessonId('');
                            setLessons([]);
                            setAssignments([]);
                        }}
                    >
                        К списку курсов
                    </button>
                </div>

                {lessonLoading && (
                    <p className="muted-copy">Загружаю уроки и задания…</p>
                )}

                <div className="cabinet-learning-layout">
                    <aside className="panel cabinet-lesson-list">
                        <h2>Уроки курса</h2>

                        {lessons.length ? lessons.map((lesson, index) => {
                            const lessonId = getLessonId(lesson);
                            const completed = completedLessonIds.has(String(lessonId));

                            return (
                                <button
                                    type="button"
                                    key={lessonId}
                                    className={`cabinet-lesson-link ${String(lessonId) === String(selectedLessonId) ? 'active' : ''}`}
                                    onClick={() => openLesson(lesson, selectedCourseId)}
                                >
                                    <span className={`cabinet-lesson-number ${completed ? 'completed' : ''}`}>
                                        {completed ? '✓' : index + 1}
                                    </span>

                                    <span>
                                        <strong>{lesson?.title || `Урок ${index + 1}`}</strong>
                                        <small>{completed ? 'Завершён' : 'Не завершён'}</small>
                                    </span>
                                </button>
                            );
                        }) : (
                            <p className="muted-copy">Уроки не найдены.</p>
                        )}
                    </aside>

                    <div className="cabinet-lesson-content">
                        {selectedLesson ? (
                            <article className="panel">
                                <span className="section-kicker">УРОК</span>
                                <h2>{selectedLesson.title || 'Урок'}</h2>

                                {selectedLesson.description && (
                                    <p>{selectedLesson.description}</p>
                                )}

                                {selectedLesson.imageUrl && (
                                    <div className="cabinet-lesson-image-wrapper">
                                        <img
                                            src={lessonFileUrl(selectedLesson.imageUrl)}
                                            role="button"
                                            tabIndex={0}
                                            onClick={event => openImagePreview(event, 'Иллюстрация к уроку')}
                                            onKeyDown={event => handleImagePreviewKeyDown(event, 'Иллюстрация к уроку')}
                                            alt={`Иллюстрация к уроку ${selectedLesson.title || ''}`}
                                        />
                                    </div>
                                )}

                                {selectedLesson.videoUrl && (
                                    <div className="cabinet-video-wrapper">
                                        <video
                                            ref={lessonVideoRef}
                                            controls
                                            controlsList="nodownload"
                                            playsInline
                                            preload="metadata"
                                            src={lessonVideoSrc}
                                            onLoadedMetadata={handleVideoLoadedMetadata}
                                            onError={handleVideoError}
                                            onTimeUpdate={handleVideoTimeUpdate}
                                        >
                                            Твой браузер не поддерживает видео.
                                        </video>
                                    </div>
                                )}

                                {selectedLessonProgress?.videoWatched === true && (
                                    <p className="muted-copy" role="status">
                                        ✓ Видео просмотрено
                                    </p>
                                )}

                                {lessonMaterials.length > 0 && (
                                    <div className="cabinet-lesson-material">
                                        <h3>Материалы урока</h3>

                                        {lessonMaterials.map((material, index) => (
                                            <p key={material.id ?? `legacy-${index}`}>
                                                <button
                                                    type="button"
                                                    className="secondary-button"
                                                    onClick={() => downloadPrivateFile(
                                                        material.downloadUrl,
                                                        material.fileName
                                                    ).catch(downloadError => {
                                                        setError(
                                                            downloadError.message
                                                            || 'Не удалось скачать материал урока.'
                                                        );
                                                    })}
                                                >
                                                    📎 {material.fileName || 'Скачать учебный материал'}
                                                </button>
                                            </p>
                                        ))}
                                    </div>
                                )}

                                {selectedLesson.content && (
                                    <div className="cabinet-lesson-text">
                                        {selectedLesson.content}
                                    </div>
                                )}

                                <div className="cabinet-assignment-list">
                                    <h3>Задания к уроку</h3>

                                    {assignments.length
                                        ? assignments.map(renderAssignment)
                                        : (
                                            <p className="muted-copy">
                                                Для этого урока пока нет заданий.
                                            </p>
                                        )}
                                </div>

                                {!isParent && (
                                    <>
                                        {!areLessonAssignmentsCompleted && assignments.length > 0 && (
                                            <p className="cabinet-lesson-completion-hint">
                                                Чтобы завершить урок, выполни все задания. Уже пройденные задания сохраняются.
                                            </p>
                                        )}
                                        <button
                                            type="button"
                                            className="primary-button"
                                            disabled={!areLessonAssignmentsCompleted}
                                            onClick={markLessonCompleted}
                                        >
                                            {areLessonAssignmentsCompleted
                                                ? 'Отметить урок завершённым'
                                                : 'Сначала выполни все задания'}
                                        </button>
                                    </>
                                )}
                            </article>
                        ) : (
                            <EmptyState
                                title="Выбери урок"
                                text="Список уроков курса находится слева."
                            />
                        )}
                    </div>
                </div>
            </section>
        );
    };

    const renderSchedule = () => (
        <section className="section-block">
            <div className="section-heading">
                <div>
                    <span className="section-kicker">ПЛАНИРУЙ ОБУЧЕНИЕ</span>
                    <h1>Моё расписание</h1>
                    <p className="muted-copy">
                        Все учебные шаги и назначенные занятия в одном календаре.
                        План адаптируется к твоему прогрессу.
                    </p>
                </div>
            </div>

            <article className="panel cabinet-schedule-planner-panel">
                {!isParent ? (
                    <form
                        className="schedule-preferences"
                        onSubmit={saveSchedulePreferences}
                    >
                        <div className="schedule-preferences-heading">
                            <div>
                                <span className="section-kicker">ТВОЙ РИТМ</span>
                                <h2>Настрой учебное расписание</h2>
                                <p>
                                    Выбирай удобные дни и время. Это рекомендация:
                                    заниматься можно и в любые другие дни.
                                </p>
                            </div>
                            <span className="schedule-preferences-icon">✦</span>
                        </div>

                        <div className="schedule-preferences-days">
                            <span className="schedule-preferences-label">
                                Дни занятий
                            </span>
                            <div className="schedule-day-options">
                                {WEEK_DAYS.map(day => (
                                    <button
                                        key={day.value}
                                        type="button"
                                        className={
                                            schedulePreferences.days.includes(day.value)
                                                ? 'schedule-day-option active'
                                                : 'schedule-day-option'
                                        }
                                        aria-pressed={schedulePreferences.days.includes(day.value)}
                                        onClick={() => toggleScheduleDay(day.value)}
                                    >
                                        {day.label}
                                    </button>
                                ))}
                            </div>
                        </div>

                        <div className="schedule-preferences-fields">
                            <label className="schedule-preference-field">
                                <span className="schedule-preferences-label">
                                    Начало занятий
                                </span>
                                <input
                                    type="time"
                                    value={schedulePreferences.startTime}
                                    onChange={event => setSchedulePreferences(previous => ({
                                        ...previous,
                                        startTime: event.target.value
                                    }))}
                                    required
                                />
                            </label>

                            <label className="schedule-preference-field">
                                <span className="schedule-preferences-label">
                                    Количество уроков в день
                                </span>
                                <select
                                    value={schedulePreferences.lessonsPerDay}
                                    onChange={event => setSchedulePreferences(previous => ({
                                        ...previous,
                                        lessonsPerDay: event.target.value
                                    }))}
                                >
                                    <option value="1">1 урок</option>
                                    <option value="2">2 урока</option>
                                    <option value="3">3 урока</option>
                                    <option value="4">4 урока</option>
                                    <option value="5">5 уроков</option>
                                </select>
                            </label>

                            <button
                                className="primary-button schedule-preferences-save"
                                type="submit"
                                disabled={savingSchedulePreferences}
                            >
                                {savingSchedulePreferences
                                    ? 'Сохраняю...'
                                    : 'Сохранить настройки'}
                            </button>
                        </div>
                    </form>
                ) : (
                    <div className="schedule-parent-notice">
                        <strong>Расписание ученика</strong>
                        <p>
                            Ученик может самостоятельно менять дни и время занятий.
                            План не ограничивает возможность заниматься в любое время.
                        </p>
                    </div>
                )}

                <ScheduleCalendar
                    schedule={schedule}
                    onStartLesson={openScheduledLesson}
                />
            </article>
        </section>
    );

    const renderProjects = () => {
        const projectAttempts = attempts.filter(attempt => {
            const type = String(
                attempt?.assignmentType
                || attempt?.assignment?.assignmentType
                || ''
            ).toUpperCase();

            return ['FILE_UPLOAD', 'HANDWRITING', 'ESSAY'].includes(type);
        });

        const downloadProjectFile = (attemptId, fileType, fileName) => {
            downloadPrivateAssignmentFile(
                attemptId,
                fileType,
                fileName
            ).catch(error => {
                window.alert(
                    error.message || 'Не удалось скачать файл.'
                );
            });
        };

        const renderSubmission = attempt => {
            const answer = String(
                attempt?.submittedAnswer
                || attempt?.answer
                || ''
            );

            if (!answer) {
                return <p>Работа отправлена.</p>;
            }

            if (answer.startsWith('/uploads/assignments/files/')) {
                return (
                    <p>
                        <button
                            type="button"
                            className="cabinet-link-button"
                            onClick={() => downloadProjectFile(
                                attempt.id,
                                'submission',
                                'Работа ученика'
                            )}
                        >
                            Скачать прикреплённую работу
                        </button>
                    </p>
                );
            }

            if (answer.startsWith('/uploads/')) {
                return (
                    <p>
                        <a
                            href={`${API_URL.replace('/api', '')}${answer}`}
                            target="_blank"
                            rel="noreferrer"
                        >
                            Открыть прикреплённую работу
                        </a>
                    </p>
                );
            }

            return (
                <p
                    style={{
                        whiteSpace: 'pre-wrap',
                        overflowWrap: 'anywhere',
                    }}
                >
                    {answer}
                </p>
            );
        };

        const renderReviewStatus = attempt => {
            if (attempt.reviewStatus === 'CHECKED') {
                return (
                    <strong>
                        Работа проверена · Оценка: {attempt.teacherGrade ?? '—'}/5
                    </strong>
                );
            }

            if (attempt.reviewStatus === 'IN_PROGRESS') {
                return <strong>Преподаватель проверяет работу</strong>;
            }

            return <strong>Ожидает проверки преподавателем</strong>;
        };

        return (
            <section className="section-block">
                <div className="section-heading">
                    <div>
                        <span className="section-kicker">ТВОИ РАБОТЫ</span>
                        <h1>Мои проекты</h1>
                        <p className="muted-copy">
                            Здесь собраны отправленные письменные работы,
                            файлы и результаты проверки преподавателя.
                        </p>
                    </div>
                </div>

                {projectAttempts.length ? (
                    <div className="cabinet-course-grid">
                        {projectAttempts.map((attempt, index) => (
                            <article
                                className="panel cabinet-project-card"
                                key={attempt.id ?? index}
                            >
                                <span className="section-kicker">
                                    {attempt.assignmentTitle
                                        || attempt.assignment?.title
                                        || 'Работа'}
                                </span>

                                <h3>
                                    {attempt.lessonTitle
                                        || attempt.assignment?.lesson?.title
                                        || 'Учебная работа'}
                                </h3>

                                {renderSubmission(attempt)}

                                <small className="muted-copy">
                                    {attempt.attemptedAt
                                        ? new Date(attempt.attemptedAt).toLocaleString('ru-RU')
                                        : 'Дата отправки не указана'}
                                </small>

                                <div className="cabinet-project-review">
                                    {renderReviewStatus(attempt)}

                                    {attempt.teacherComment && (
                                        <p>
                                            <b>Комментарий преподавателя:</b>{' '}
                                            {attempt.teacherComment}
                                        </p>
                                    )}

                                    {attempt.teacherFileUrl && (
                                        <p>
                                            <b>Файл преподавателя:</b>{' '}
                                            <button
                                                type="button"
                                                className="cabinet-link-button"
                                                onClick={() => downloadProjectFile(
                                                    attempt.id,
                                                    'teacher',
                                                    attempt.teacherFileName
                                                        || 'Файл преподавателя'
                                                )}
                                            >
                                                Скачать файл проверки
                                            </button>
                                        </p>
                                    )}
                                </div>
                            </article>
                        ))}
                    </div>
                ) : (
                    <EmptyState
                        title="Проектов пока нет"
                        text="Отправленные письменные работы и файлы появятся здесь после отправки преподавателю."
                    />
                )}
            </section>
        );
    };

    const renderMyReviews = () => {
        const reviewItems = attempts.filter(item =>
            ['PENDING_REVIEW', 'IN_PROGRESS', 'CHECKED'].includes(item.reviewStatus)
        );

        return (
            <section className="section-block">
                <div className="section-heading">
                    <div>
                        <span className="section-kicker">ОБРАТНАЯ СВЯЗЬ</span>
                        <h1>{isParent ? 'Домашние задания' : 'Проверка заданий'}</h1>
                        <p className="muted-copy">
                            {isParent
                                ? 'Здесь Вы можете посмотреть отправленные ребёнком работы, результаты проверки и комментарии преподавателя.'
                                : 'Здесь хранятся отправленные работы, оценки и комментарии преподавателя.'}
                        </p>
                    </div>
                </div>

                {reviewItems.length ? (
                    <div className="cabinet-course-grid">
                        {reviewItems.map(item => (
                            <article className="panel cabinet-project-card" key={item.id}>
                                <span className="section-kicker">
                                    {item.assignmentTitle || 'Задание'}
                                </span>

                                <h3>{item.lessonTitle || 'Урок'}</h3>

                                {String(item.submittedAnswer || '').startsWith('/uploads/assignments/files/') ? (
                                    <p>
                                        <a
                                            href="#"
                                            onClick={event => {
                                                event.preventDefault();
                                                downloadPrivateAssignmentFile(
                                                    item.id,
                                                    'submission',
                                                    'Работа ученика'
                                                ).catch(error => {
                                                    window.alert(error.message || 'Не удалось скачать файл.');
                                                });
                                            }}
                                        >
                                            Открыть прикреплённый файл
                                        </a>
                                    </p>
                                ) : String(item.submittedAnswer || '').startsWith('/uploads/') ? (
                                    <p>
                                        <a
                                            href={`${SERVER_URL}${item.submittedAnswer}`}
                                            target="_blank"
                                            rel="noreferrer"
                                        >
                                            Открыть прикреплённый файл
                                        </a>
                                    </p>
                                ) : ['TEST', 'MATCHING'].includes(String(item.assignmentType || '').toUpperCase()) ? null : (
                                    <p
                                        style={{
                                            whiteSpace: 'pre-wrap',
                                            overflowWrap: 'anywhere',
                                        }}
                                    >
                                        {item.submittedAnswer}
                                    </p>
                                )}
                                <strong>
                                    {item.reviewStatus === 'CHECKED'
                                        ? `Оценка: ${item.teacherGrade ?? '—'}/5`
                                        : item.reviewStatus === 'IN_PROGRESS'
                                            ? 'Преподаватель проверяет работу'
                                            : 'Ожидает проверки преподавателем'}
                                </strong>

                                {item.teacherComment && (
                                    <p>
                                        <b>Комментарий преподавателя:</b> {item.teacherComment}
                                    </p>
                                )}

                                {item.teacherFileUrl && (
                                    <p>
                                        <b>Файл преподавателя:</b>{' '}
                                        <a
                                            href="#"
                                            onClick={event => {
                                                event.preventDefault();
                                                downloadPrivateAssignmentFile(
                                                    item.id,
                                                    'teacher',
                                                    item.teacherFileName || 'Файл преподавателя'
                                                ).catch(error => {
                                                    window.alert(error.message || 'Не удалось скачать файл.');
                                                });
                                            }}
                                        >
                                            {item.teacherFileName || 'Открыть файл'}
                                        </a>
                                    </p>
                                )}

                                {item.reviewedAt && (
                                    <small className="muted-copy">
                                        Проверено: {new Date(item.reviewedAt).toLocaleString('ru-RU')}
                                    </small>
                                )}
                            </article>
                        ))}
                    </div>
                ) : (
                    <EmptyState
                        title={isParent ? "Пока нет отправленных заданий" : "Пока нет работ на проверку"}
                        text={isParent
                            ? "Когда ребёнок отправит работу, она появится здесь. После проверки Вы увидите оценку и комментарий преподавателя."
                            : "Когда ты отправишь письменное задание, оно появится здесь. После проверки преподаватель оставит оценку и комментарий."}
                    />
                )}
            </section>
        );
    };

    const renderAchievements = () => {
        const achievements = [
            {
                id: 'first-course',
                title: 'Начало пути',
                description: 'У тебя есть хотя бы один курс.',
                achieved: courses.length > 0,
                icon: '✦',
            },
            {
                id: 'first-lesson',
                title: 'Первый шаг',
                description: 'Заверши свой первый урок.',
                achieved: completedCount >= 1,
                icon: '✓',
            },
            {
                id: 'five-lessons',
                title: 'Уверенный темп',
                description: 'Заверши пять уроков.',
                achieved: completedCount >= 5,
                icon: '★',
            },
            {
                id: 'ten-attempts',
                title: 'Практика',
                description: 'Отправь десять ответов на задания.',
                achieved: attempts.length >= 10,
                icon: '✎',
            },
        ];

        return (
            <section className="section-block">
                <div className="section-heading">
                    <div>
                        <span className="section-kicker">ТВОИ УСПЕХИ</span>
                        <h1>Достижения</h1>
                        <p className="muted-copy">
                            Достижения формируются по данным прогресса, доступным в кабинете.
                        </p>
                    </div>
                </div>

                <div className="cabinet-achievements-grid">
                    {achievements.map(achievement => (
                        <article
                            className={`panel cabinet-achievement-card ${achievement.achieved ? 'earned' : ''}`}
                            key={achievement.id}
                        >
                            <div className="cabinet-achievement-icon">
                                {achievement.icon}
                            </div>

                            <h3>{achievement.title}</h3>
                            <p>{achievement.description}</p>

                            <span className="cabinet-achievement-status">
                                {achievement.achieved ? 'Получено' : 'Ещё впереди'}
                            </span>
                        </article>
                    ))}
                </div>
            </section>
        );
    };

    const renderProfile = () => (
        <section className="section-block">
            <div className="section-heading">
                <div>
                    <span className="section-kicker">ЛИЧНЫЕ ДАННЫЕ</span>
                    <h1>Профиль</h1>
                    <p className="muted-copy">
                        Обнови имя и контактные данные. Email и роль доступны только для просмотра.
                    </p>
                </div>
            </div>

            <article className="panel cabinet-profile-panel">
                <form className="cabinet-profile-form" onSubmit={saveProfile}>
                    <label className="cabinet-field">
                        <span>Имя</span>

                        <input
                            type="text"
                            value={profileForm.fullName}
                            onChange={event => setProfileForm(previous => ({
                                ...previous,
                                fullName: event.target.value,
                            }))}
                            required
                            maxLength={100}
                        />
                    </label>

                    <label className="cabinet-field">
                        <span>Email</span>

                        <input
                            type="email"
                            value={profile?.email || ''}
                            readOnly
                        />
                    </label>

                    <label className="cabinet-field">
                        <span>Телефон</span>

                        <input
                            type="tel"
                            value={profileForm.phone}
                            onChange={event => setProfileForm(previous => ({
                                ...previous,
                                phone: event.target.value,
                            }))}
                            maxLength={30}
                            placeholder="+7..."
                        />
                    </label>

                    <label className="cabinet-field">
                        <span>Telegram</span>

                        <input
                            type="text"
                            value={profileForm.telegramUsername}
                            onChange={event => setProfileForm(previous => ({
                                ...previous,
                                telegramUsername: event.target.value,
                            }))}
                            maxLength={100}
                            placeholder="username"
                        />
                    </label>

                    <label className="cabinet-field">
                        <span>Часовой пояс</span>

                        <select
                            value={profileForm.timeZone}
                            onChange={event => setProfileForm(previous => ({
                                ...previous,
                                timeZone: event.target.value,
                            }))}
                            required
                        >
                            {TIME_ZONE_OPTIONS.map(zone => (
                                <option key={zone} value={zone}>
                                    {zone}
                                </option>
                            ))}
                        </select>

                        <small className="muted-copy">
                            Время расписания и учебной активности будет
                            рассчитываться по этому часовому поясу.
                        </small>
                    </label>

                    <label className="cabinet-field">
                        <span>Роль</span>

                        <input
                            type="text"
                            value={getRoleLabel(profile?.role)}
                            readOnly
                        />
                    </label>

                    <button
                        type="submit"
                        className="primary-button"
                        disabled={savingProfile}
                    >
                        {savingProfile ? 'Сохраняю…' : 'Сохранить профиль'}
                    </button>
                </form>
            </article>

            <article className="panel cabinet-profile-panel" style={{ marginTop: 20 }}>
                <h2>Безопасность</h2>

                <p className="muted-copy">
                    Для завершения текущего сеанса выйди из аккаунта.
                </p>

                <button
                    type="button"
                    className="secondary-button"
                    onClick={logout}
                >
                    Выйти из аккаунта
                </button>
            </article>
        </section>
    );

    const renderParentControls = () => {
        if (!isParent) return null;

        if (childDashboardOpen) {
            return (
                <section className="panel cabinet-parent-panel cabinet-parent-child-mode">
                    <div className="cabinet-parent-heading">
                        <span className="cabinet-parent-icon" aria-hidden="true">⌂</span>
                        <div>
                            <span className="section-kicker">КАБИНЕТ УЧЕНИКА</span>
                            <h2>{selectedChild?.fullName || selectedChild?.email || 'Кабинет ребёнка'}</h2>
                            <p>Вы просматриваете курсы, прогресс и расписание выбранного ученика.</p>
                        </div>
                    </div>
                    <button type="button" className="secondary-button" onClick={() => setChildDashboardOpen(false)}>
                        ← Вернуться к выбору ребёнка
                    </button>
                </section>
            );
        }

        if (loading && children.length === 0) {
            return (
                <section className="panel cabinet-parent-panel">
                    <div className="cabinet-parent-heading">
                        <span className="cabinet-parent-icon" aria-hidden="true">⌂</span>
                        <div>
                            <span className="section-kicker">СЕМЕЙНЫЙ ДОСТУП</span>
                            <h2>Обучение ребёнка</h2>
                            <p>Проверяю список привязанных учеников…</p>
                        </div>
                    </div>
                </section>
            );
        }

        return (
            <section className="panel cabinet-parent-panel">
                <div className="cabinet-parent-heading">
                    <span className="cabinet-parent-icon" aria-hidden="true">⌂</span>
                    <div>
                        <span className="section-kicker">СЕМЕЙНЫЙ ДОСТУП</span>
                        <h2>Обучение ребёнка</h2>
                        <p>Выберите ученика, чтобы посмотреть его курсы, расписание и результаты занятий.</p>
                    </div>
                </div>

                {children.length === 0 ? (
                    <div className="cabinet-parent-next-step">
                        <div>
                            <strong>Следующий шаг — зарегистрируйте ребёнка</strong>
                            <p>Создайте для него отдельный аккаунт ученика. Мы автоматически свяжем его с вашим родительским кабинетом.</p>
                        </div>
                        <button type="button" className="primary-button" onClick={startChildRegistration}>
                            Зарегистрировать ребёнка →
                        </button>
                    </div>
                ) : (
                    <div className="cabinet-parent-controls-grid">
                        <label className="cabinet-field">
                            <span>Мой ученик</span>
                            <select
                                value={selectedChildId}
                                onChange={event => { setSelectedChildId(event.target.value); setChildDashboardOpen(false); }}
                            >
                                <option value="">Выберите ученика</option>
                                {children.map(child => (
                                    <option key={child.id} value={child.id}>
                                        {child.fullName || child.email || `Ученик ${child.id}`}
                                    </option>
                                ))}
                            </select>
                        </label>
                        <div className="cabinet-parent-actions">
                            <button
                                type="button"
                                className="secondary-button"
                                onClick={startChildRegistration}
                            >
                                Зарегистрировать ещё ребёнка
                            </button>
                        </div>
                        <form className="cabinet-link-student-form" onSubmit={linkStudent}>
                            <label className="cabinet-field">
                                <span>Привязать уже созданный аккаунт по email</span>
                                <input
                                    type="email"
                                    value={linkEmail}
                                    onChange={event => setLinkEmail(event.target.value)}
                                    placeholder="student@example.com"
                                    required
                                />
                            </label>
                            <label className="cabinet-field">
                                <span>Пароль ученика</span>
                                <input
                                    type="password"
                                    value={linkPassword}
                                    onChange={event => setLinkPassword(event.target.value)}
                                    autoComplete="off"
                                    required
                                />
                            </label>
                            <button type="submit" className="secondary-button">
                                Привязать ученика
                            </button>
                        </form>
                    </div>
                )}
            </section>
        );
    };

    const renderContent = () => {
        if (loading) {
            return (
                <div className="cabinet-loading">
                    <div className="cabinet-loading-spinner" />
                    <p>Загружаю личный кабинет…</p>
                </div>
            );
        }

        switch (page) {
            case 'home':
                return renderHome();
            case 'courses':
                return renderCourses();
            case 'progress':
                return renderProgress();
            case 'tracker':
                return renderTracker();
            case 'path':
                return renderPath();
            case 'diagnostic':
                return (
                    <EntranceDiagnostic
                        onComplete={() => {
                            refreshStudentData(selectedChildId);
                        }}
                    />
                );
            case 'projects':
                return renderProjects();
            case 'reviews':
                return renderMyReviews();
            case 'achievements':
                return renderAchievements();
            case 'schedule':
                return renderSchedule();
            case 'profile':
                return renderProfile();
            default:
                return renderHome();
        }
    };

    return (
        <div className="cabinet-layout">
            <aside className={`cabinet-sidebar ${mobileMenuOpen ? "mobile-menu-open" : ""}`}>
                <button
                    type="button"
                    className="cabinet-brand"
                    onClick={() => openPage('home')}
                >
                    <span className="cabinet-brand-mark">ПЗ</span>

                    <span>
                        <strong>Путь знаний</strong>
                        <small>Онлайн-образование</small>
                    </span>
                </button>

                <button
                    type="button"
                    className="cabinet-menu-toggle"
                    aria-label={mobileMenuOpen ? 'Закрыть меню' : 'Открыть меню'}
                    aria-expanded={mobileMenuOpen}
                    onClick={() => setMobileMenuOpen(open => !open)}
                >
                    <span />
                    <span />
                    <span />
                </button>

                <div className="cabinet-user-mini">
                    <div className="cabinet-user-avatar">
                        {(profile?.fullName || 'П').trim().charAt(0).toUpperCase()}
                    </div>

                    <div>
                        <strong>{profile?.fullName || 'Пользователь'}</strong>
                        <small>{getRoleLabel(profile?.role)}</small>
                    </div>
                </div>

                <nav className="cabinet-navigation" aria-label="Навигация кабинета">
                    {NAVIGATION.filter(item => {
                        if (isParent) {
                            return ['home', 'schedule', 'reviews', 'profile'].includes(item.id);
                        }

                        return true;
                    }).map(item => (
                        <button
                            type="button"
                            key={item.id}
                            className={`cabinet-nav-item ${page === item.id ? 'active' : ''}`}
                            onClick={() => openPage(item.id)}
                        >
                            <span className="cabinet-nav-icon">{item.icon}</span>
                            <span>{isParent && item.id === 'reviews' ? 'Домашние задания' : item.label}</span>
                        </button>
                    ))}
                
                    {['TEACHER', 'MANAGER', 'LEADERSHIP', 'ADMIN'].includes(profile?.role) && (
                        <>
                            {(profile?.role === 'ADMIN'
                                || (Array.isArray(profile?.adminPermissions)
                                    && profile.adminPermissions.length > 0)) && (
                                <button
                                    type="button"
                                    className="cabinet-nav-item"
                                    onClick={() => {
                                        setMobileMenuOpen(false);
                                        navigate('/admin');
                                    }}
                                >
                                    <span className="cabinet-nav-icon">⚙</span>
                                    <span>Рабочая панель</span>
                                </button>
                            )}
                            {(profile?.role === 'ADMIN'
                                || profile?.adminPermissions?.includes('MANAGE_ASSIGNMENTS')) && (
                                <button
                                    type="button"
                                    className="cabinet-nav-item"
                                    onClick={() => {
                                        setMobileMenuOpen(false);
                                        navigate('/teacher');
                                    }}
                                >
                                    <span className="cabinet-nav-icon">✎</span>
                                    <span>Проверка работ</span>
                                </button>
                            )}
                            {(profile?.role === 'ADMIN'
                                || profile?.adminPermissions?.includes('MANAGE_CRM')) && (
                                <button
                                    type="button"
                                    className="cabinet-nav-item"
                                    onClick={() => {
                                        setMobileMenuOpen(false);
                                        navigate('/crm');
                                    }}
                                >
                                    <span className="cabinet-nav-icon">▦</span>
                                    <span>CRM</span>
                                </button>
                            )}
                        </>
                    )}
</nav>

                <div className="cabinet-sidebar-bottom">
                    <button
                        type="button"
                        className="cabinet-nav-item"
                        onClick={() => {
                            setMobileMenuOpen(false);
                            navigate('/courses');
                        }}
                    >
                        <span className="cabinet-nav-icon">⌕</span>
                        <span>Каталог курсов</span>
                    </button>

                    <button
                        type="button"
                        className="cabinet-nav-item"
                        onClick={() => {
                            setMobileMenuOpen(false);
                            logout();
                        }}
                    >
                        <span className="cabinet-nav-icon">↪</span>
                        <span>Выйти</span>
                    </button>
                </div>
            </aside>

            <main className="cabinet-main">
                <header className="cabinet-topbar">
                    <div>
                        <span className="cabinet-topbar-label">ЛИЧНЫЙ КАБИНЕТ</span>
                        <strong>
                            {isParent && page === 'reviews'
                                ? 'Домашние задания'
                                : NAVIGATION.find(item => item.id === page)?.label || 'Главная'}
                        </strong>
                    </div>

                    <div className="cabinet-topbar-actions">
                        {isParent && selectedChild && (
                            <span className="cabinet-child-chip">
                                Ученик: {selectedChild.fullName || selectedChild.email}
                            </span>
                        )}

                    </div>
                </header>

                {error && (
                    <div className="cabinet-alert error" role="alert">
                        <span>{error}</span>
                        <button type="button" onClick={() => setError('')}>×</button>
                    </div>
                )}

                {notice && (
                    <div className="cabinet-alert success" role="status">
                        <span>{notice}</span>
                        <button type="button" onClick={() => setNotice('')}>×</button>
                    </div>
                )}

                {renderParentControls()}

                {renderContent()}
                {imagePreview && (
                    <div
                        className="cabinet-image-preview"
                        role="dialog"
                        aria-modal="true"
                        aria-label="Увеличенное изображение"
                        onClick={() => setImagePreview(null)}
                    >
                        <button
                            type="button"
                            className="cabinet-image-preview-close"
                            aria-label="Закрыть изображение"
                            onClick={() => setImagePreview(null)}
                        >
                            ×
                        </button>
                        <img
                            src={imagePreview.src}
                            alt={imagePreview.alt}
                            onClick={event => event.stopPropagation()}
                        />
                        <span className="cabinet-image-preview-hint">
                            Нажми вне изображения или Esc, чтобы закрыть
                        </span>
                    </div>
                )}

                <footer className="cabinet-footer">
                    <span>© Путь знаний</span>
                    <span>Учись в своём темпе</span>
                </footer>
            </main>
        </div>
    );
}

export default CabinetPage;