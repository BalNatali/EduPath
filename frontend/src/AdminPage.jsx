import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import AdminAssignmentReview from './AdminAssignmentReview';
import AdminUsers from './AdminUsers';
import AdminDiagnostic from './AdminDiagnostic';
import AdminDiagnosticResults from './AdminDiagnosticResults';
import { downloadPrivateFile } from './privateAssignmentFile';
import './AdminPage.css';
import { API_URL, SERVER_URL } from './config.js';
import useLessonVideoSrc from './useLessonVideoSrc.js';


const MENU_ITEMS = [
    { id: 'users', title: 'Пользователи', icon: '👥' },
    { id: 'sections', title: 'Разделы', icon: '📁' },
    { id: 'courses', title: 'Курсы', icon: '📚' },
    { id: 'lessons', title: 'Уроки', icon: '🎬' },
    { id: 'assignments', title: 'Задания', icon: '✏️' },
    { id: 'reviews', title: 'Проверка заданий', icon: '📝' },
    { id: 'diagnostics', title: 'Входная диагностика', icon: '🧠' },
    { id: 'diagnostic-results', title: 'Результаты диагностики', icon: '📊' }
];

const TAB_PERMISSIONS = {
    users: ['MANAGE_USERS', 'MANAGE_STAFF', 'MANAGE_COURSE_ACCESS', 'MANAGE_SCHEDULES'],
    sections: ['MANAGE_COURSES'],
    courses: ['MANAGE_COURSES'],
    lessons: ['MANAGE_LESSONS'],
    assignments: ['MANAGE_ASSIGNMENTS'],
    reviews: ['MANAGE_ASSIGNMENTS']
};

// Формирую правильный адрес изображения или файла.
function fileUrl(path) {
    if (!path) return '';
    if (/^https?:\/\//i.test(path)) return path;
    return `${SERVER_URL}${path.startsWith('/') ? path : `/${path}`}`;
}

// Получаю токен авторизации из используемого приложением хранилища.
function getStoredToken() {
    return localStorage.getItem('edupath_token');
}

// Сохраняю поле поиска между перерисовками, чтобы курсор не терял фокус.
function SearchField({ search, setSearch, placeholder }) {
    return (
        <label className="admin-field admin-search">
            Поиск
            <input
                type="search"
                value={search}
                onChange={event => setSearch(event.target.value)}
                placeholder={placeholder}
            />
        </label>
    );
}

const FileField = ({
    label,
    accept,
    onChange,
    onMessage,
    hint,
    currentFile,
    selectedFile,
    multiple = false,
    allowedExtensions = null,
    maxSize = 50 * 1024 * 1024
}) => (
    <label className="admin-field">
        {label}
        <input
            type="file"
            accept={accept}
            multiple={multiple}
            onChange={event => {
                const files = Array.from(event.target.files || []);

                if (allowedExtensions && files.length) {
                    const invalidFormat = files.filter(file => {
                        const extension = file.name
                            .slice(file.name.lastIndexOf('.'))
                            .toLowerCase();
                        return !allowedExtensions.includes(extension);
                    });

                    const tooLarge = files.filter(file => file.size > maxSize);

                    if (invalidFormat.length || tooLarge.length) {
                        const details = [];

                        if (invalidFormat.length) {
                            details.push(
                                `Неподдерживаемый формат: ${invalidFormat.map(file => file.name).join(', ')}.`
                            );
                        }

                        if (tooLarge.length) {
                            details.push(
                                `Файлы больше 50 МБ: ${tooLarge.map(file => file.name).join(', ')}.`
                            );
                        }

                        onMessage(
                            `${details.join(' ')} Допустимые форматы: ${allowedExtensions.join(', ')}. Максимальный размер одного файла — 50 МБ.`
                        );

                        onChange(multiple ? [] : null);
                        event.target.value = '';
                        return;
                    }
                }

                onMessage('');
                if (multiple) {
                    // Добавляю новые файлы к уже выбранным, не заменяя их.
                    onChange(previousFiles => {
                        const existingFiles = Array.isArray(previousFiles)
                            ? previousFiles
                            : [];

                        const newFiles = files.filter(file =>
                            !existingFiles.some(existingFile =>
                                existingFile.name === file.name &&
                                existingFile.size === file.size &&
                                existingFile.lastModified === file.lastModified
                            )
                        );

                        return [...existingFiles, ...newFiles];
                    });
                } else {
                    onChange(files[0] || null);
                }
            }}
        />
        <span className="admin-file-status">
            {multiple
                ? selectedFile?.length
                    ? `Выбрано новых файлов: ${selectedFile.length}`
                    : 'Можно выбрать несколько файлов. Старые вложения сохраняются.'
                : selectedFile
                    ? `Выбран новый файл: ${selectedFile.name}`
                    : currentFile
                        ? 'Текущий файл сохранён.'
                        : 'Файл ещё не загружен.'}
        </span>
        {hint && <span className="admin-hint">{hint}</span>}
    </label>
);

const FormActions = ({ saveLabel, loading, onCancel }) => (
    <div className="admin-form-actions">
        <button className="admin-primary-button" disabled={loading}>
            {loading ? 'Сохраняю...' : saveLabel}
        </button>
        <button
            type="button"
            className="admin-secondary-button"
            onClick={onCancel}
        >
            Отмена
        </button>
    </div>
);

const ItemActions = ({ onEdit, onDelete, loading }) => (
    <div className="admin-item-actions">
        <button
            className="admin-secondary-button"
            onClick={onEdit}
        >
            ✏️ Редактировать
        </button>
        <button
            className="admin-danger-button"
            disabled={loading}
            onClick={onDelete}
        >
            Удалить
        </button>
    </div>
);

function AdminPage() {
    const navigate = useNavigate();
    const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

    const [activeTab, setActiveTab] = useState(null);
    const [isAdmin, setIsAdmin] = useState(false);
    const [currentPermissions, setCurrentPermissions] = useState([]);

    // Показываю кнопку CRM администратору и сотрудникам с правом на CRM.
    const canOpenCrm = isAdmin || currentPermissions.includes('MANAGE_CRM');

    const visibleMenuItems = isAdmin
        ? MENU_ITEMS
        : MENU_ITEMS.filter(item =>
            (TAB_PERMISSIONS[item.id] || []).some(permission =>
                currentPermissions.includes(permission)
            )
        );
    const [screen, setScreen] = useState('list');
    const [search, setSearch] = useState('');
    const [courses, setCourses] = useState([]);
    const [sections, setSections] = useState([]);
    const [lessons, setLessons] = useState([]);
    const [assignments, setAssignments] = useState([]);

    const [courseId, setCourseId] = useState('');
    const [lessonId, setLessonId] = useState('');

    const [editingCourseId, setEditingCourseId] = useState(null);
    const [editingSectionId, setEditingSectionId] = useState(null);
    const [editingLessonId, setEditingLessonId] = useState(null);
    const [editingLessonData, setEditingLessonData] = useState(null);
    const [editingAssignmentId, setEditingAssignmentId] = useState(null);
    const [editingAssignmentData, setEditingAssignmentData] = useState(null);

    const [courseTitle, setCourseTitle] = useState('');
    const [courseDescription, setCourseDescription] = useState('');
    const [courseSectionId, setCourseSectionId] = useState('');
    const [coursePrice, setCoursePrice] = useState('1000');
    const [courseKnowledgeLevels, setCourseKnowledgeLevels] = useState(['BEGINNER']);
    const [courseMinAge, setCourseMinAge] = useState('');
    const [courseMaxAge, setCourseMaxAge] = useState('');
    const [courseImageFile, setCourseImageFile] = useState(null);
    const [courseCurrentImageUrl, setCourseCurrentImageUrl] = useState('');

    const [sectionName, setSectionName] = useState('');
    const [sectionDescription, setSectionDescription] = useState('');
    const [sectionImageFile, setSectionImageFile] = useState(null);
    const [sectionCurrentImageUrl, setSectionCurrentImageUrl] = useState('');

    const [lessonTitle, setLessonTitle] = useState('');
    const [lessonDescription, setLessonDescription] = useState('');
    const [lessonOrder, setLessonOrder] = useState('1');
    const [lessonDuration, setLessonDuration] = useState('45');
    const [lessonImageFile, setLessonImageFile] = useState(null);
    const [lessonVideoFile, setLessonVideoFile] = useState(null);
    const [lessonMaterialsFiles, setLessonMaterialsFiles] = useState([]);
    const [editingLessonMaterials, setEditingLessonMaterials] = useState([]);

    const [assignmentTitle, setAssignmentTitle] = useState('');
    const [assignmentDescription, setAssignmentDescription] = useState('');
    const [correctAnswers, setCorrectAnswers] = useState('');
    const [assignmentType, setAssignmentType] = useState('TEXT');
    const [testOptions, setTestOptions] = useState([
        { id: 1, text: 'Вариант ответа', correct: true, imageUrl: '', imageFile: null },
        { id: 2, text: 'Другой вариант', correct: false, imageUrl: '', imageFile: null }
    ]);
    const [matchingPairs, setMatchingPairs] = useState([
        { leftText: 'Слово', rightText: 'Перевод', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null },
        { leftText: 'Дом', rightText: 'House', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null }
    ]);
    const [manualReviewRequired, setManualReviewRequired] = useState(false);
    const [assignmentOrder, setAssignmentOrder] = useState('1');
    const [imageFile, setImageFile] = useState(null);
    const [assignmentFiles, setAssignmentFiles] = useState([]);
    const [editingAssignmentFiles, setEditingAssignmentFiles] = useState([]);

    const [message, setMessage] = useState('');
    const [loading, setLoading] = useState(false);

    // Получаю токен авторизации и формирую заголовки запросов.
    const getHeaders = useCallback((includeJson = true) => {
        const token = getStoredToken();
        const headers = {};

        if (token) headers.Authorization = `Bearer ${token}`;
        if (includeJson) headers['Content-Type'] = 'application/json';

        return headers;
    }, []);

    // Отправляю запросы к backend и обрабатываю ответы сервера.
    const request = useCallback(async (url, options = {}) => {
        const isFormData = options.body instanceof FormData;

        const response = await fetch(url, {
            ...options,
            headers: {
                ...getHeaders(!isFormData),
                ...options.headers
            }
        });

        if (!response.ok) {
            const text = await response.text();
            let message = text || `Ошибка запроса: ${response.status}`;
            try {
                const payload = JSON.parse(text);
                message = payload.message || payload.detail || payload.error || message;
            } catch {
                // Оставляю исходный текст ответа, если сервер вернул не JSON.
            }
            throw new Error(message);
        }

        if (response.status === 204) return null;

        const text = await response.text();
        return text ? JSON.parse(text) : null;
    }, [getHeaders]);

    // Получаю временную ссылку для предпросмотра видео и продлеваю её во время просмотра.
    const {
        src: lessonVideoSrc,
        videoRef: lessonVideoRef,
        handleLoadedMetadata: handleVideoLoadedMetadata,
        handleError: handleVideoError,
    } = useLessonVideoSrc({
        lessonId: editingLessonData?.id,
        enabled: Boolean(editingLessonData?.id && editingLessonData?.videoUrl),
        loadStreamUrl: async lessonId => {
            const result = await request(`${API_URL}/lessons/${lessonId}/video/access`);
            return result?.streamUrl ? fileUrl(result.streamUrl) : '';
        },
    });

    // Загружаю список разделов.
    const loadSections = useCallback(async () => {
        const data = await request(`${API_URL}/course-sections`);
        setSections(Array.isArray(data) ? data : []);
    }, [request]);

    // Загружаю список курсов.
    const loadCourses = useCallback(async () => {
        const data = await request(`${API_URL}/courses`);
        setCourses(Array.isArray(data) ? data : []);
    }, [request]);

    // Загружаю уроки выбранного курса или уроки всех курсов.
    const loadLessons = useCallback(async (id = courseId) => {
        if (id) {
            const data = await request(`${API_URL}/courses/${id}/lessons`);
            setLessons(
                (Array.isArray(data) ? data : []).map(lesson => ({
                    ...lesson,
                    courseId: lesson.courseId ?? lesson.course?.id ?? id
                }))
            );
            return;
        }

        const courseList = courses.length
            ? courses
            : await request(`${API_URL}/courses`);

        const lessonLists = await Promise.all(
            courseList.map(async course => {
                const data = await request(`${API_URL}/courses/${course.id}/lessons`);

                return (Array.isArray(data) ? data : []).map(lesson => ({
                    ...lesson,
                    courseId: lesson.courseId ?? course.id
                }));
            })
        );

        setLessons(lessonLists.flat());
    }, [courseId, courses, request]);

    // Загружаю задания выбранного урока или задания всех уроков.
    const loadAssignments = useCallback(async (id = lessonId) => {
        if (id) {
            const data = await request(`${API_URL}/lessons/${id}/assignments`);
            setAssignments(Array.isArray(data) ? data : []);
            return;
        }

        const lessonList = lessons.length
            ? lessons
            : await (async () => {
                const courseList = courses.length
                    ? courses
                    : await request(`${API_URL}/courses`);

                const lessonLists = await Promise.all(
                    courseList.map(async course => {
                        const data = await request(`${API_URL}/courses/${course.id}/lessons`);

                        return (Array.isArray(data) ? data : []).map(lesson => ({
                            ...lesson,
                            courseId: lesson.courseId ?? course.id
                        }));
                    })
                );

                return lessonLists.flat();
            })();

        const assignmentLists = await Promise.all(
            lessonList.map(async lesson => {
                const data = await request(`${API_URL}/lessons/${lesson.id}/assignments`);

                return (Array.isArray(data) ? data : []).map(assignment => ({
                    ...assignment,
                    lessonId: assignment.lessonId ?? lesson.id
                }));
            })
        );

        setAssignments(assignmentLists.flat());
    }, [lessonId, lessons, courses, request]);

    // Проверяю профиль и разрешения до загрузки административных данных.
    useEffect(() => {
        if (!getStoredToken()) {
            navigate('/login', { replace: true });
            return;
        }

        let cancelled = false;

        async function loadInitialData() {
            setLoading(true);
            setMessage('');

            try {
                const profile = await request(`${API_URL}/profile`);

                if (cancelled) return;

                const admin = profile.role === 'ADMIN';
                const permissions = Array.isArray(profile.adminPermissions)
                    ? profile.adminPermissions
                    : [];
                const firstPermittedTab = admin
                    ? 'users'
                    : MENU_ITEMS.find(item =>
                        (TAB_PERMISSIONS[item.id] || []).some(permission => permissions.includes(permission))
                    )?.id;

                setIsAdmin(admin);
                setCurrentPermissions(permissions);
                setActiveTab(firstPermittedTab || null);

                const canLoadCatalog = admin || permissions.some(permission =>
                    ['MANAGE_COURSES', 'MANAGE_LESSONS', 'MANAGE_ASSIGNMENTS'].includes(permission)
                );
                if (canLoadCatalog) {
                    const [sectionData, courseData] = await Promise.all([
                        request(`${API_URL}/course-sections`),
                        request(`${API_URL}/courses`)
                    ]);

                    if (cancelled) return;

                    setSections(Array.isArray(sectionData) ? sectionData : []);
                    setCourses(Array.isArray(courseData) ? courseData : []);
                }

                if (!firstPermittedTab) {
                    // CRM доступна отдельным рабочим пространством, а не разделом старой админки.
                    if (!admin && permissions.includes('MANAGE_CRM')) {
                        navigate('/crm', { replace: true });
                    } else {
                        navigate('/app', { replace: true });
                    }
                    return;
                }
            } catch (error) {
                if (!cancelled) {
                    setActiveTab(null);
                    setMessage(`Не удалось проверить права доступа или загрузить данные: ${error.message}`);
                }
            } finally {
                if (!cancelled) setLoading(false);
            }
        }

        loadInitialData();

        return () => {
            cancelled = true;
        };
    }, [navigate, request]);

    // Загружаю уроки при изменении курса.
    useEffect(() => {
        let cancelled = false;

        async function load() {
            try {
                let list;

                if (!courseId) {
                    const lessonLists = await Promise.all(
                        courses.map(async course => {
                            const data = await request(`${API_URL}/courses/${course.id}/lessons`);

                            return (Array.isArray(data) ? data : []).map(lesson => ({
                                ...lesson,
                                courseId: lesson.courseId ?? course.id
                            }));
                        })
                    );

                    list = lessonLists.flat();
                } else {
                    const data = await request(`${API_URL}/courses/${courseId}/lessons`);
                    list = (Array.isArray(data) ? data : []).map(lesson => ({
                        ...lesson,
                        courseId: lesson.courseId ?? lesson.course?.id ?? courseId
                    }));
                }

                if (cancelled) return;

                setLessons(list);

                setLessonId(current =>
                    list.some(item => String(item.id) === String(current))
                        ? current
                        : ''
                );
            } catch (error) {
                if (!cancelled) {
                    setMessage(`Не удалось загрузить уроки: ${error.message}`);
                }
            }
        }

        load();

        return () => {
            cancelled = true;
        };
    }, [courseId, courses, request]);

    // Загружаю задания при изменении урока или списка уроков.
    useEffect(() => {
        let cancelled = false;

        async function load() {
            try {
                if (lessonId) {
                    const data = await request(`${API_URL}/lessons/${lessonId}/assignments`);

                    if (!cancelled) {
                        setAssignments(Array.isArray(data) ? data : []);
                    }

                    return;
                }

                const assignmentLists = await Promise.all(
                    lessons.map(async lesson => {
                        const data = await request(`${API_URL}/lessons/${lesson.id}/assignments`);

                        return (Array.isArray(data) ? data : []).map(assignment => ({
                            ...assignment,
                            lessonId: assignment.lessonId ?? lesson.id
                        }));
                    })
                );

                if (!cancelled) {
                    setAssignments(assignmentLists.flat());
                }
            } catch (error) {
                if (!cancelled) {
                    setMessage(`Не удалось загрузить задания: ${error.message}`);
                }
            }
        }

        load();

        return () => {
            cancelled = true;
        };
    }, [lessonId, lessons, request]);

    // Загружаю файл или изображение через multipart/form-data.
    const uploadFile = async (url, file) => {
        if (!file) return;

        const formData = new FormData();
        formData.append('file', file);

        await request(url, {
            method: 'POST',
            body: formData
        });
    };

    // Отображаю изображение, если оно задано.
    const renderImage = (path, alt) => path ? (
        <img
            className="admin-item-image"
            src={fileUrl(path)}
            alt={alt || 'Изображение'}
        />
    ) : null;

    const openForm = () => {
        setScreen('form');
        setMessage('');
    };

    const returnToList = () => {
        setScreen('list');
        setMessage('');
    };

    // Очищаю форму раздела перед созданием.
    const resetSectionForm = () => {
        setEditingSectionId(null);
        setSectionName('');
        setSectionDescription('');
        setSectionImageFile(null);
        setSectionCurrentImageUrl('');
    };

    // Очищаю форму курса перед созданием.
    const resetCourseForm = () => {
        setEditingCourseId(null);
        setCourseTitle('');
        setCourseDescription('');
        setCourseSectionId('');
        setCoursePrice('1000');
        setCourseKnowledgeLevels(['BEGINNER']);
        setCourseMinAge('');
        setCourseMaxAge('');
        setCourseImageFile(null);
        setCourseCurrentImageUrl('');
    };

    // Очищаю форму урока перед созданием.
    const resetLessonForm = () => {
        setEditingLessonId(null);
        setEditingLessonData(null);
        setLessonTitle('');
        setLessonDescription('');
        setLessonOrder(String(lessons.length + 1));
        setLessonDuration('45');
        setLessonImageFile(null);
        setLessonVideoFile(null);
        setLessonMaterialsFiles([]);
        setEditingLessonMaterials([]);
    };

    // Очищаю форму задания перед созданием.
    const resetAssignmentForm = () => {
        setEditingAssignmentId(null);
        setEditingAssignmentData(null);
        setAssignmentTitle('');
        setAssignmentDescription('');
        setCorrectAnswers('');
        setAssignmentType('TEXT');

  setTestOptions([
    {id: 1, text: 'Вариант ответа', correct: true, imageUrl: '', imageFile: null},
    {id: 2, text: 'Другой вариант', correct: false, imageUrl: '', imageFile: null}
  ]);
  setMatchingPairs([
    {leftText: 'Слово', rightText: 'Перевод', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null},
    {leftText: 'Дом', rightText: 'House', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null}
  ]);

        setManualReviewRequired(false);
        setImageFile(null);
        setAssignmentFiles([]);
        setEditingAssignmentFiles([]);
        setAssignmentOrder(String(assignments.length + 1));
    };

    // Сохраняю раздел и его изображение.
    const handleSaveSection = async event => {
        event.preventDefault();

        if (!sectionName.trim()) {
            setMessage('Укажите название раздела.');
            return;
        }

        setLoading(true);
        setMessage('');

        try {
            const body = {
                name: sectionName.trim(),
                description: sectionDescription.trim() || null,
                imageUrl: sectionCurrentImageUrl || null
            };

            const saved = editingSectionId
                ? await request(`${API_URL}/course-sections/${editingSectionId}`, {
                    method: 'PUT',
                    body: JSON.stringify(body)
                })
                : await request(`${API_URL}/course-sections`, {
                    method: 'POST',
                    body: JSON.stringify(body)
                });

            const id = editingSectionId || saved?.id;

            if (sectionImageFile && id) {
                await uploadFile(
                    `${API_URL}/course-sections/${id}/image`,
                    sectionImageFile
                );
            }

            resetSectionForm();
            setScreen('list');
            await loadSections();
            setMessage('Раздел сохранён.');
        } catch (error) {
            setMessage(`Не удалось сохранить раздел: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleEditSection = section => {
        setEditingSectionId(section.id);
        setSectionName(section.name || '');
        setSectionDescription(section.description || '');
        setSectionImageFile(null);
        setSectionCurrentImageUrl(section.imageUrl || '');
        openForm();
    };

    const handleDeleteSectionImage = async () => {
        if (!editingSectionId || !sectionCurrentImageUrl) return;
        if (!window.confirm('Удалить изображение этого раздела?')) return;
        setLoading(true);
        setMessage('');
        try {
            await request(`${API_URL}/course-sections/${editingSectionId}/image`, { method: 'DELETE' });
            setSectionCurrentImageUrl('');
            setSectionImageFile(null);
            await loadSections();
            setMessage('Изображение раздела удалено.');
        } catch (error) {
            setMessage(`Не удалось удалить изображение: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleDeleteSection = async section => {
        if (!window.confirm(`Удалить раздел «${section.name}»?`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/course-sections/${section.id}`, {
                method: 'DELETE'
            });

            await loadSections();
            setMessage('Раздел удалён.');
        } catch (error) {
            setMessage(`Не удалось удалить раздел: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Сохраняю курс вместе с ценой и загружаю изображение.
    const handleSaveCourse = async event => {
        event.preventDefault();

        if (!courseTitle.trim()) {
            setMessage('Укажите название курса.');
            return;
        }

        if (
            coursePrice.trim() !== ''
            && (!Number.isFinite(Number(coursePrice)) || Number(coursePrice) < 0)
        ) {
            setMessage('Цена курса должна быть неотрицательным числом.');
            return;
        }

        const ageFields = [
            ['Минимальный возраст', courseMinAge],
            ['Максимальный возраст', courseMaxAge]
        ];

        for (const [label, value] of ageFields) {
            if (value.trim() !== '') {
                const age = Number(value);
                if (!Number.isInteger(age) || age < 5 || age > 100) {
                    setMessage(`${label}: укажите целое число от 5 до 100 лет.`);
                    return;
                }
            }
        }

        if (
            courseMinAge.trim() !== ''
            && courseMaxAge.trim() !== ''
            && Number(courseMinAge) > Number(courseMaxAge)
        ) {
            setMessage('Минимальный возраст не может быть больше максимального.');
            return;
        }

        if (!courseKnowledgeLevels.length) {
            setMessage('Выберите хотя бы один уровень знаний для курса.');
            return;
        }

        setLoading(true);
        setMessage('');

        try {
            const body = {
                title: courseTitle.trim(),
                description: courseDescription.trim() || null,
                sectionId: courseSectionId ? Number(courseSectionId) : null,
                price: coursePrice.trim() === '' ? null : Number(coursePrice),
                knowledgeLevels: courseKnowledgeLevels,
                minAge: courseMinAge.trim() === '' ? null : Number(courseMinAge),
                maxAge: courseMaxAge.trim() === '' ? null : Number(courseMaxAge),
            };

            const saved = editingCourseId
                ? await request(`${API_URL}/courses/${editingCourseId}`, {
                    method: 'PUT',
                    body: JSON.stringify(body),
                })
                : await request(`${API_URL}/courses`, {
                    method: 'POST',
                    body: JSON.stringify(body),
                });

            const id = editingCourseId || saved?.id;

            if (courseImageFile && id) {
                await uploadFile(`${API_URL}/courses/${id}/image`, courseImageFile);
            }

            resetCourseForm();
            setScreen('list');
            await loadCourses();
            setMessage('Курс и его цена сохранены.');
        } catch (error) {
            setMessage(`Не удалось сохранить курс: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleEditCourse = course => {
        setEditingCourseId(course.id);
        setCourseTitle(course.title || '');
        setCourseDescription(course.description || '');
        setCourseSectionId(String(course.sectionId ?? course.section?.id ?? ''));
        setCoursePrice(String(course.price ?? 1000));
        setCourseKnowledgeLevels(
            Array.isArray(course.knowledgeLevels) && course.knowledgeLevels.length
                ? course.knowledgeLevels
                : course.knowledgeLevel ? [course.knowledgeLevel] : ['BEGINNER']
        );
        setCourseMinAge(course.minAge == null ? '' : String(course.minAge));
        setCourseMaxAge(course.maxAge == null ? '' : String(course.maxAge));
        setCourseImageFile(null);
        setCourseCurrentImageUrl(course.imageUrl || '');
        openForm();
    };

    const handleDeleteCourseImage = async () => {
        if (!editingCourseId || !courseCurrentImageUrl) return;

        if (!window.confirm('Удалить обложку этого курса?')) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/courses/${editingCourseId}/image`, {
                method: 'DELETE'
            });

            setCourseCurrentImageUrl('');
            setCourseImageFile(null);
            setMessage('Обложка курса удалена.');
            await loadCourses();
        } catch (error) {
            setMessage(`Не удалось удалить обложку: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleDeleteCourse = async course => {
        if (!window.confirm(`Удалить курс «${course.title}» вместе со всеми уроками, заданиями, ответами учеников и прогрессом? Это действие нельзя отменить.`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/courses/${course.id}`, {
                method: 'DELETE'
            });

            await loadCourses();
            setMessage('Курс удалён.');
        } catch (error) {
            setMessage(`Не удалось удалить курс: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Сохраняю урок, его длительность, видео и дополнительные материалы.
    const handleSaveLesson = async event => {
        event.preventDefault();

        if (!courseId) {
            setMessage('Сначала выберите курс.');
            return;
        }

        if (!lessonTitle.trim()) {
            setMessage('Укажите название урока.');
            return;
        }

        const duration = Number(lessonDuration);

        if (!Number.isInteger(duration) || duration < 5 || duration > 180) {
            setMessage('Длительность урока должна быть целым числом от 5 до 180 минут.');
            return;
        }

        setLoading(true);
        setMessage('');

        try {
            const body = {
                title: lessonTitle.trim(),
                description: lessonDescription.trim() || null,
                orderNumber: Number(lessonOrder),
                durationMinutes: duration
            };

            const saved = editingLessonId
                ? await request(`${API_URL}/lessons/${editingLessonId}`, {
                    method: 'PUT',
                    body: JSON.stringify(body)
                })
                : await request(`${API_URL}/courses/${courseId}/lessons`, {
                    method: 'POST',
                    body: JSON.stringify(body)
                });

            const id = editingLessonId || saved?.id;

            if (lessonImageFile && id) {
                await uploadFile(`${API_URL}/lessons/${id}/image`, lessonImageFile);
            }

            if (lessonVideoFile && id) {
                await uploadFile(`${API_URL}/lessons/${id}/video`, lessonVideoFile);
            }

            // Добавляю каждый новый материал отдельно, сохраняя прежние.
            if (lessonMaterialsFiles.length && id) {
                for (const file of lessonMaterialsFiles) {
                    await uploadFile(`${API_URL}/lessons/${id}/materials`, file);
                }
            }

            resetLessonForm();
            setScreen('list');
            await loadLessons(courseId);
            setMessage('Урок сохранён.');
        } catch (error) {
            setMessage(`Не удалось сохранить урок: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Загружаю полные данные урока перед открытием формы редактирования.
    const handleEditLesson = async lesson => {
        setLoading(true);
        setMessage('');

        try {
            const fullLesson = await request(`${API_URL}/lessons/${lesson.id}`);

            setEditingLessonId(fullLesson.id);
            setEditingLessonData(fullLesson);
            setCourseId(String(fullLesson.courseId ?? fullLesson.course?.id ?? courseId ?? ''));
            setLessonTitle(fullLesson.title || '');
            setLessonDescription(fullLesson.description || '');
            setLessonOrder(String(fullLesson.orderNumber ?? 1));
            setLessonDuration(String(fullLesson.durationMinutes ?? 45));
            setLessonImageFile(null);
            setLessonVideoFile(null);
            setLessonMaterialsFiles([]);

            const materials = await request(
                `${API_URL}/lessons/${fullLesson.id}/materials`
            );
            setEditingLessonMaterials(
                Array.isArray(materials) ? materials : []
            );

            openForm();
        } catch (error) {
            setMessage(`Не удалось загрузить урок: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Удаляю выбранный файл урока и обновляю данные формы.
    const handleDeleteLessonFile = async fileType => {
        const fileNames = {
            image: 'изображение',
            video: 'видео',
            materials: 'материалы'
        };

        const fileName = fileNames[fileType];

        if (!editingLessonId || !fileName) return;

        if (!window.confirm(`Удалить ${fileName} урока?`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/lessons/${editingLessonId}/${fileType}`, {
                method: 'DELETE'
            });

            const updatedLesson = await request(
                `${API_URL}/lessons/${editingLessonId}`
            );

            setEditingLessonData(updatedLesson);
            setMessage(`${fileName.charAt(0).toUpperCase()}${fileName.slice(1)} удалены.`);
        } catch (error) {
            setMessage(`Не удалось удалить файл: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleDeleteLesson = async lesson => {
        if (!window.confirm(`Удалить урок «${lesson.title}» вместе с заданиями, ответами учеников и прогрессом? Это действие нельзя отменить.`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/lessons/${lesson.id}`, {
                method: 'DELETE'
            });

            await loadLessons(courseId);
            setMessage('Урок удалён.');
        } catch (error) {
            setMessage(`Не удалось удалить урок: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Сохраняю задание с одним или несколькими допустимыми ответами.
    const handleSaveAssignment = async event => {
        event.preventDefault();

        const answers = correctAnswers
            .split('|')
            .map(item => item.trim())
            .filter(Boolean);

        if (!lessonId) {
            setMessage('Сначала выберите урок.');
            return;
        }

        if (!assignmentTitle.trim()) {
            setMessage('Укажите название задания.');
            return;
        }

        if (assignmentType === 'TEXT' && !answers.length) {
            setMessage('Для текстового задания укажите хотя бы один правильный ответ.');
            return;
        }

        if (assignmentType === 'TEST') {
            if (!testOptions.length || !testOptions.some(option => option.correct)) {
                setMessage('Добавьте варианты и отметьте правильный ответ.');
                return;
            }
            if (testOptions.some(option => !option.text.trim() && !option.imageUrl && !option.imageFile)) {
                setMessage('У каждого варианта должен быть текст или изображение.');
                return;
            }
        }

        if (assignmentType === 'MATCHING') {
            if (!matchingPairs.length || matchingPairs.some(pair =>
                (!pair.leftText.trim() && !pair.leftImageUrl && !pair.leftImageFile) ||
                (!pair.rightText.trim() && !pair.rightImageUrl && !pair.rightImageFile)
            )) {
                setMessage('Заполните обе стороны каждой пары текстом или изображением.');
                return;
            }
        }

        setLoading(true);
        setMessage('');

        try {
            const uploadConstructorImage = async file => {
                if (!file) return '';
                const formData = new FormData();
                formData.append('file', file);
                const result = await request(`${API_URL}/assignments/additional-image`, {
                    method: 'POST',
                    body: formData
                });
                return result.imageUrl;
            };

            const preparedOptions = assignmentType === 'TEST'
                ? await Promise.all(testOptions.map(async option => ({
                    id: option.id,
                    text: option.text.trim(),
                    correct: Boolean(option.correct),
                    imageUrl: await uploadConstructorImage(option.imageFile) || option.imageUrl || ''
                })))
                : [];

            const preparedPairs = assignmentType === 'MATCHING'
                ? await Promise.all(matchingPairs.map(async pair => {
                    const leftImageUrl = await uploadConstructorImage(pair.leftImageFile) || pair.leftImageUrl || '';
                    const rightImageUrl = await uploadConstructorImage(pair.rightImageFile) || pair.rightImageUrl || '';
                    return {
                        left: pair.leftText.trim(),
                        right: pair.rightText.trim(),
                        leftText: pair.leftText.trim(),
                        rightText: pair.rightText.trim(),
                        leftImageUrl,
                        rightImageUrl
                    };
                }))
                : [];

            const body = {
                title: assignmentTitle.trim(),
                description: assignmentDescription.trim() || '',
                correctAnswer: answers.join('|'),
                assignmentType,
                optionsJson: assignmentType === 'TEST' ? JSON.stringify(preparedOptions) : null,
                pairsJson: assignmentType === 'MATCHING' ? JSON.stringify(preparedPairs) : null,
                manualReviewRequired: manualReviewRequired || ['ESSAY', 'HANDWRITING', 'FILE_UPLOAD'].includes(assignmentType),
                orderNumber: Number(assignmentOrder)
            };

            const saved = editingAssignmentId
                ? await request(`${API_URL}/assignments/${editingAssignmentId}`, {
                    method: 'PUT',
                    body: JSON.stringify(body)
                })
                : await request(`${API_URL}/lessons/${lessonId}/assignments`, {
                    method: 'POST',
                    body: JSON.stringify(body)
                });

            const id = editingAssignmentId || saved?.id;

            if (imageFile && id) {
                await uploadFile(`${API_URL}/assignments/${id}/image`, imageFile);
            }

            // Добавляю новые файлы задания, не заменяя существующие.
            if (assignmentFiles.length && id) {
                for (const file of assignmentFiles) {
                    await uploadFile(`${API_URL}/assignments/${id}/file`, file);
                }
            }

            resetAssignmentForm();
            setScreen('list');
            await loadAssignments(lessonId);
            setMessage('Задание сохранено.');
        } catch (error) {
            setMessage(`Не удалось сохранить задание: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Загружаю полные данные задания перед его редактированием.
    const handleEditAssignment = async assignment => {
        setLoading(true);
        setMessage('');

        try {
            const fullAssignment = await request(
                `${API_URL}/assignments/${assignment.id}/admin-details`
            );

            const assignmentLessonId = fullAssignment.lessonId ?? assignment.lessonId;
            const assignmentLesson = lessons.find(
                lesson => String(lesson.id) === String(assignmentLessonId)
            );
            const assignmentCourseId =
                assignmentLesson?.courseId ??
                assignmentLesson?.course?.id ??
                courseId;

            if (assignmentCourseId != null && assignmentCourseId !== '') {
                setCourseId(String(assignmentCourseId));
            }

            if (assignmentLessonId != null) {
                setLessonId(String(assignmentLessonId));
            }

            setEditingAssignmentId(fullAssignment.id);
            setEditingAssignmentData(fullAssignment);

            setAssignmentTitle(fullAssignment.title || '');
            setAssignmentDescription(fullAssignment.description || '');
            setCorrectAnswers(fullAssignment.correctAnswer || '');
            setAssignmentType(fullAssignment.assignmentType || 'TEXT');
            let parsedOptions = [];
            try {
                const value = JSON.parse(fullAssignment.optionsJson || '[]');
                parsedOptions = Array.isArray(value) ? value : (value.options || []);
            } catch {
                parsedOptions = [];
            }

            setTestOptions(parsedOptions.length
                ? parsedOptions.map((option, index) => ({
                    ...option,
                    id: option.id ?? index + 1,
                    text: String(option.text ?? option.title ?? option.value ?? ''),
                    correct: option.correct === true || option.isCorrect === true,
                    imageUrl: option.imageUrl ?? option.image ?? '',
                    imageFile: null
                }))
                : [{id: 1, text: 'Вариант ответа', correct: true, imageUrl: '', imageFile: null}]
            );

            let parsedPairs = [];
            try {
                const value = JSON.parse(fullAssignment.pairsJson || '[]');
                parsedPairs = Array.isArray(value) ? value : (value.pairs || []);
            } catch {
                parsedPairs = [];
            }

            setMatchingPairs(parsedPairs.length
                ? parsedPairs.map(pair => ({
                    ...pair,
                    leftText: String(pair.leftText ?? pair.left ?? pair.question ?? ''),
                    rightText: String(pair.rightText ?? pair.right ?? pair.answer ?? ''),
                    leftImageUrl: pair.leftImageUrl ?? pair.leftImage ?? '',
                    rightImageUrl: pair.rightImageUrl ?? pair.rightImage ?? '',
                    leftImageFile: null,
                    rightImageFile: null
                }))
                : [{leftText: 'Слово', rightText: 'Перевод', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null}]
            );

            setManualReviewRequired(Boolean(fullAssignment.manualReviewRequired));
            setAssignmentOrder(String(fullAssignment.orderNumber ?? 1));

            setImageFile(null);
            setAssignmentFiles([]);

            const files = await request(
                `${API_URL}/assignments/${fullAssignment.id}/files`
            );
            setEditingAssignmentFiles(
                Array.isArray(files) ? files : []
            );

            openForm();
            setMessage('Проверьте тип задания и его настройки перед сохранением.');
        } catch (error) {
            setMessage(`Не удалось загрузить задание: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Удаляю выбранный файл задания и обновляю данные формы.
    const handleDeleteAssignmentFile = async fileType => {
        const fileNames = {
            image: 'изображение',
            file: 'дополнительный файл'
        };

        const fileName = fileNames[fileType];

        if (!editingAssignmentId || !fileName) return;

        if (!window.confirm(`Удалить ${fileName} задания?`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(
                `${API_URL}/assignments/${editingAssignmentId}/${fileType}`,
                { method: 'DELETE' }
            );

            const updatedAssignment = await request(
                `${API_URL}/assignments/${editingAssignmentId}`
            );

            setEditingAssignmentData(updatedAssignment);
            setImageFile(null);

            if (fileType === 'file') {
                const files = await request(
                    `${API_URL}/assignments/${editingAssignmentId}/files`
                );
                setEditingAssignmentFiles(
                    Array.isArray(files) ? files : []
                );
            }

            setMessage(`${fileName.charAt(0).toUpperCase()}${fileName.slice(1)} удалён.`);
        } catch (error) {
            setMessage(`Не удалось удалить файл: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    const handleDeleteAssignment = async assignment => {
        if (!window.confirm(`Удалить задание «${assignment.title}» вместе с ответами учеников? Это действие нельзя отменить.`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(`${API_URL}/assignments/${assignment.id}`, {
                method: 'DELETE'
            });

            await loadAssignments(lessonId);
            setMessage('Задание удалено.');
        } catch (error) {
            setMessage(`Не удалось удалить задание: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Фильтрую отображаемые записи по поисковому запросу.
    const normalizedSearch = search.trim().toLowerCase();

    const filteredSections = sections.filter(item =>
        `${item.name || ''} ${item.description || ''}`
            .toLowerCase()
            .includes(normalizedSearch)
    );

    const filteredCourses = courses.filter(item =>
        `${item.title || ''} ${item.description || ''}`
            .toLowerCase()
            .includes(normalizedSearch)
    );

    const filteredLessons = lessons.filter(item => {
        const belongsToCourse = !courseId ||
            String(item.courseId ?? item.course?.id ?? '') === String(courseId);

        return belongsToCourse &&
            `${item.title || ''} ${item.description || ''}`
                .toLowerCase()
                .includes(normalizedSearch);
    });

    const filteredAssignments = assignments.filter(item => {
        const itemLessonId = item.lessonId ?? item.lesson?.id ?? '';

        const belongsToLesson = !lessonId ||
            String(itemLessonId) === String(lessonId);

        const belongsToCourse = !courseId || lessons.some(lesson =>
            String(lesson.id) === String(itemLessonId) &&
            String(lesson.courseId ?? lesson.course?.id ?? courseId) === String(courseId)
        );

        return belongsToLesson && belongsToCourse &&
            `${item.title || ''} ${item.description || ''} ${item.fileName || ''}`
                .toLowerCase()
                .includes(normalizedSearch);
    });

    const headings = {
        users: 'Пользователи',
        sections: 'Разделы',
        courses: 'Курсы',
        lessons: 'Уроки',
        assignments: 'Задания',
        reviews: 'Проверка домашних заданий',
        diagnostics: 'Входная диагностика',
        'diagnostic-results': 'Результаты диагностики'
    };

    // Переключаю раздел панели и очищаю поиск.
    const handleTabChange = tab => {
        const requiredPermissions = TAB_PERMISSIONS[tab] || [];
        const allowed = isAdmin || requiredPermissions.some(permission =>
            currentPermissions.includes(permission)
        );
        if (!allowed) return;

        setMobileMenuOpen(false);
        setActiveTab(tab);
        setScreen('list');
        setSearch('');
        setMessage('');
    };

    // Удаляю один дополнительный материал урока.
    const handleDeleteLessonMaterial = async material => {
        if (!editingLessonId || material.id == null) {
            setMessage('Старый материал без отдельной записи нельзя удалить этим способом.');
            return;
        }

        if (!window.confirm(`Удалить файл «${material.fileName}»?`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(
                `${API_URL}/lessons/${editingLessonId}/materials/${material.id}`,
                { method: 'DELETE' }
            );

            const materials = await request(
                `${API_URL}/lessons/${editingLessonId}/materials`
            );
            setEditingLessonMaterials(
                Array.isArray(materials) ? materials : []
            );
            setMessage('Материал удалён.');
        } catch (error) {
            setMessage(`Не удалось удалить материал: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    // Удаляю один дополнительный файл задания.
    const handleDeleteAssignmentAdditionalFile = async file => {
        if (!editingAssignmentId) return;

        if (!window.confirm(`Удалить файл «${file.fileName}»?`)) return;

        setLoading(true);
        setMessage('');

        try {
            await request(
                `${API_URL}/assignments/${editingAssignmentId}/files/${file.id}`,
                { method: 'DELETE' }
            );

            const files = await request(
                `${API_URL}/assignments/${editingAssignmentId}/files`
            );
            setEditingAssignmentFiles(
                Array.isArray(files) ? files : []
            );
            setMessage('Файл задания удалён.');
        } catch (error) {
            setMessage(`Не удалось удалить файл: ${error.message}`);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="admin-page">
            <aside className={`admin-sidebar ${mobileMenuOpen ? "mobile-menu-open" : ""}`}>
                <div className="admin-brand">
                    <span className="admin-brand-icon">П</span>
                    <div>
                        <strong>Путь знаний</strong>
                        <span>Панель администратора</span>
                    </div>
                </div>

                <button
                    type="button"
                    className="admin-menu-toggle"
                    aria-label={mobileMenuOpen ? 'Закрыть меню' : 'Открыть меню'}
                    aria-expanded={mobileMenuOpen}
                    onClick={() => setMobileMenuOpen(open => !open)}
                >
                    <span />
                    <span />
                    <span />
                </button>

                <nav className="admin-menu">
                    {visibleMenuItems.map(item => (
                        <button
                            key={item.id}
                            className={`admin-menu-item ${activeTab === item.id ? 'active' : ''}`}
                            onClick={() => handleTabChange(item.id)}
                        >
                            <span>{item.icon}</span>
                            {item.title}
                        </button>
                    ))}
                </nav>

                {canOpenCrm && (
                    <button
                        type="button"
                        className="admin-primary-button admin-crm-launcher"
                        onClick={() => {
                            setMobileMenuOpen(false);
                            navigate('/crm');
                        }}
                    >
                        <span aria-hidden="true">▦</span> CRM
                    </button>
                )}

                <button
                    className="admin-secondary-button admin-back-button"
                    onClick={() => {
                        setMobileMenuOpen(false);
                        navigate('/app');
                    }}
                >
                    ← В личный кабинет
                </button>
            </aside>

            <main className="admin-main">
                <header className="admin-header">
                    <div>
                        <span className="admin-eyebrow">Управление платформой</span>
                        <h1>{headings[activeTab]}</h1>
                    </div>

                    <button
                        className="admin-secondary-button"
                        onClick={() => navigate('/')}
                    >
                        Открыть сайт
                    </button>
                </header>

                {message && (
                    <div className="admin-message" role="status">
                        {message}
                    </div>
                )}

                {loading && (
                    <div className="admin-loading">Загружаю данные...</div>
                )}

                {activeTab === 'users' && <AdminUsers />}

                {activeTab === 'reviews' && <AdminAssignmentReview />}
                {activeTab === 'diagnostics' && (
                    <AdminDiagnostic request={request} sections={sections} courses={courses} />
                )}

                {activeTab === 'diagnostic-results' && (
                    <AdminDiagnosticResults request={request} />
                )}

                {activeTab === 'sections' && (
                    <>
                        {screen === 'form' ? (
                            <section className="admin-panel admin-editor">
                                <form onSubmit={handleSaveSection}>
                                    <label className="admin-field">
                                        Название раздела
                                        <input
                                            value={sectionName}
                                            onChange={event => setSectionName(event.target.value)}
                                            required
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Описание
                                        <textarea
                                            value={sectionDescription}
                                            onChange={event => setSectionDescription(event.target.value)}
                                            rows={4}
                                        />
                                    </label>

                                    {sectionCurrentImageUrl && (
                                        <div className="admin-current-image">
                                            <img src={fileUrl(sectionCurrentImageUrl)} alt="Текущая обложка раздела" />
                                            <a href={fileUrl(sectionCurrentImageUrl)} target="_blank" rel="noreferrer">Открыть изображение</a>
                                            <button type="button" className="admin-danger-button" onClick={handleDeleteSectionImage} disabled={loading}>Удалить изображение</button>
                                        </div>
                                    )}
                                    <FileField
                                        onMessage={setMessage}
                                        label={sectionCurrentImageUrl ? "Заменить изображение раздела" : "Изображение раздела"}
                                        accept="image/png,image/jpeg,image/webp,image/gif"
                                        onChange={setSectionImageFile}
                                        currentFile={sectionCurrentImageUrl}
                                        selectedFile={sectionImageFile}
                                        hint="Форматы: JPG, PNG, WEBP, GIF. Размер — до 5 МБ."
                                    />

                                    <FormActions
                                        loading={loading}
                                        onCancel={returnToList}
                                        saveLabel={editingSectionId ? 'Сохранить раздел' : 'Создать раздел'}
                                    />
                                </form>
                            </section>
                        ) : (
                            <>
                                <div className="admin-toolbar">
                                    <button
                                        className="admin-primary-button"
                                        onClick={() => {
                                            resetSectionForm();
                                            openForm();
                                        }}
                                    >
                                        + Добавить раздел
                                    </button>
                                </div>

                                <SearchField
                                    search={search}
                                    setSearch={setSearch}
                                    placeholder="Найти раздел..."
                                />

                                <section className="admin-panel">
                                    {filteredSections.length === 0 ? (
                                        <p>Разделы не найдены.</p>
                                    ) : (
                                        <div className="admin-items">
                                            {filteredSections.map(section => (
                                                <article className="admin-item" key={section.id}>
                                                    {renderImage(section.imageUrl, section.name)}

                                                    <div className="admin-item-content">
                                                        <h4>{section.name}</h4>
                                                        <p>{section.description}</p>
                                                    </div>

                                                    <ItemActions
                                                        loading={loading}
                                                        onEdit={() => handleEditSection(section)}
                                                        onDelete={() => handleDeleteSection(section)}
                                                    />
                                                </article>
                                            ))}
                                        </div>
                                    )}
                                </section>
                            </>
                        )}
                    </>
                )}

                {activeTab === 'courses' && (
                    <>
                        {screen === 'form' ? (
                            <section className="admin-panel admin-editor">
                                <form onSubmit={handleSaveCourse}>
                                    <label className="admin-field">
                                        Название курса
                                        <input
                                            value={courseTitle}
                                            onChange={event => setCourseTitle(event.target.value)}
                                            required
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Описание курса
                                        <textarea
                                            value={courseDescription}
                                            onChange={event => setCourseDescription(event.target.value)}
                                            rows={4}
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Раздел
                                        <select
                                            value={courseSectionId}
                                            onChange={event => setCourseSectionId(event.target.value)}
                                        >
                                            <option value="">Без раздела</option>
                                            {sections.map(section => (
                                                <option key={section.id} value={section.id}>
                                                    {section.name}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="admin-field">
                                        Цена за месяц, ₽
                                        <input
                                            type="number"
                                            min="0"
                                            value={coursePrice}
                                            onChange={event => setCoursePrice(event.target.value)}
                                            required
                                        />
                                        <span className="admin-hint">
                                            Цена используется для автозаполнения бюджета сделки в CRM. Её можно изменить в карточке сделки.
                                        </span>
                                    </label>

                                    <div className="admin-field">
                                        <span>Уровни знаний</span>
                                        <div className="admin-course-levels">
                                            {[
                                                ['BEGINNER', 'Начальный'],
                                                ['INTERMEDIATE', 'Средний'],
                                                ['ADVANCED', 'Продвинутый']
                                            ].map(([value, label]) => (
                                                <label key={value}>
                                                    <input
                                                        type="checkbox"
                                                        checked={courseKnowledgeLevels.includes(value)}
                                                        onChange={event => setCourseKnowledgeLevels(current =>
                                                            event.target.checked
                                                                ? [...new Set([...current, value])]
                                                                : current.filter(level => level !== value)
                                                        )}
                                                    />
                                                    {label}
                                                </label>
                                            ))}
                                        </div>
                                        <span className="admin-hint">
                                            Отметьте один или несколько уровней, на которых подходит этот курс.
                                        </span>
                                    </div>

                                    <div className="admin-form-row">
                                        <label className="admin-field">
                                            Минимальный возраст, лет
                                            <input
                                                type="number"
                                                min="5"
                                                max="100"
                                                step="1"
                                                value={courseMinAge}
                                                onChange={event => setCourseMinAge(event.target.value)}
                                                placeholder="Не ограничен"
                                            />
                                        </label>

                                        <label className="admin-field">
                                            Максимальный возраст, лет
                                            <input
                                                type="number"
                                                min="5"
                                                max="100"
                                                step="1"
                                                value={courseMaxAge}
                                                onChange={event => setCourseMaxAge(event.target.value)}
                                                placeholder="Не ограничен"
                                            />
                                        </label>
                                    </div>
                                    <span className="admin-hint">
                                        Оставьте поле пустым, если возраст не ограничен. Допустимый диапазон — от 5 до 100 лет.
                                    </span>

                                    {courseCurrentImageUrl && (
                                        <div className="admin-lesson-media admin-course-image-preview">
                                            <span className="admin-hint">Текущая обложка курса</span>
                                            <img
                                                className="admin-lesson-image"
                                                src={fileUrl(courseCurrentImageUrl)}
                                                alt={`Обложка курса ${courseTitle}`}
                                            />
                                            <a
                                                href={fileUrl(courseCurrentImageUrl)}
                                                target="_blank"
                                                rel="noreferrer"
                                            >
                                                Открыть изображение
                                            </a>
                                            <button
                                                type="button"
                                                className="admin-danger-button"
                                                onClick={handleDeleteCourseImage}
                                                disabled={loading}
                                            >
                                                Удалить обложку
                                            </button>
                                        </div>
                                    )}

                                    <FileField
                                        onMessage={setMessage}
                                        label={courseCurrentImageUrl ? "Заменить обложку курса" : "Изображение курса"}
                                        accept="image/png,image/jpeg,image/webp,image/gif"
                                        onChange={setCourseImageFile}
                                        currentFile={courseCurrentImageUrl}
                                        selectedFile={courseImageFile}
                                        hint="Форматы: JPG, PNG, WEBP, GIF. Размер — до 5 МБ."
                                    />

                                    <FormActions
                                        loading={loading}
                                        onCancel={returnToList}
                                        saveLabel={editingCourseId ? 'Сохранить курс' : 'Создать курс'}
                                    />
                                </form>
                            </section>
                        ) : (
                            <>
                                <div className="admin-toolbar">
                                    <button
                                        className="admin-primary-button"
                                        onClick={() => {
                                            resetCourseForm();
                                            openForm();
                                        }}
                                    >
                                        + Добавить курс
                                    </button>
                                </div>

                                <SearchField
                                    search={search}
                                    setSearch={setSearch}
                                    placeholder="Найти курс..."
                                />

                                <section className="admin-panel">
                                    {filteredCourses.length === 0 ? (
                                        <p>Курсы не найдены.</p>
                                    ) : (
                                        <div className="admin-items">
                                            {filteredCourses.map(course => (
                                                <article className="admin-item" key={course.id}>
                                                    {renderImage(course.imageUrl, course.title)}

                                                    <div className="admin-item-content">
                                                        <h4>{course.title}</h4>
                                                        <p>{course.description}</p>
                                                        <span className="admin-id">
                                                            {course.sectionName || course.section?.name || 'Без раздела'}
                                                        </span>
                                                        <p>Цена: {course.price ?? 1000} ₽/месяц</p>
                                                    </div>

                                                    <div className="admin-item-actions">
                                                        <button
                                                            className="admin-secondary-button"
                                                            onClick={() => {
                                                                setCourseId(String(course.id));
                                                                setLessonId('');
                                                                setActiveTab('lessons');
                                                                setScreen('list');
                                                            }}
                                                        >
                                                            Уроки
                                                        </button>

                                                        <button
                                                            className="admin-secondary-button"
                                                            onClick={() => handleEditCourse(course)}
                                                        >
                                                            ✏️ Редактировать
                                                        </button>

                                                        <button
                                                            className="admin-danger-button"
                                                            onClick={() => handleDeleteCourse(course)}
                                                            disabled={loading}
                                                        >
                                                            Удалить
                                                        </button>
                                                    </div>
                                                </article>
                                            ))}
                                        </div>
                                    )}
                                </section>
                            </>
                        )}
                    </>
                )}

                {activeTab === 'lessons' && (
                    <>
                        {screen === 'form' ? (
                            <section className="admin-panel admin-editor">
                                <form onSubmit={handleSaveLesson}>
                                    <label className="admin-field">
                                        Курс
                                        <select
                                            value={courseId}
                                            onChange={event => {
                                                setCourseId(event.target.value);
                                                setLessonId('');
                                            }}
                                            required
                                        >
                                            <option value="">Выберите курс</option>
                                            {courses.map(course => (
                                                <option key={course.id} value={course.id}>
                                                    {course.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="admin-field">
                                        Название урока
                                        <input
                                            value={lessonTitle}
                                            onChange={event => setLessonTitle(event.target.value)}
                                            required
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Описание урока
                                        <textarea
                                            value={lessonDescription}
                                            onChange={event => setLessonDescription(event.target.value)}
                                            rows={4}
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Порядок урока
                                        <input
                                            type="number"
                                            min="1"
                                            value={lessonOrder}
                                            onChange={event => setLessonOrder(event.target.value)}
                                            required
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Длительность урока, минут
                                        <input
                                            type="number"
                                            min="5"
                                            max="180"
                                            step="1"
                                            value={lessonDuration}
                                            onChange={event => setLessonDuration(event.target.value)}
                                            required
                                        />
                                        <span className="admin-hint">
                                            По умолчанию 45 минут. Допустимо от 5 до 180 минут.
                                        </span>
                                    </label>

                                    {editingLessonData && (editingLessonData.imageUrl || editingLessonData.videoUrl || editingLessonData.materialsUrl) && (
                                        <div className="admin-lesson-current-media">
                                            <h3>Текущие файлы урока</h3>

                                            {editingLessonData.imageUrl && (
                                                <div className="admin-lesson-media">
                                                    <span className="admin-hint">Изображение</span>
                                                    <img className="admin-lesson-image" src={fileUrl(editingLessonData.imageUrl)} alt={`Изображение: ${editingLessonData.title}`} />
                                                    <a href={fileUrl(editingLessonData.imageUrl)} target="_blank" rel="noreferrer">Открыть изображение</a>
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteLessonFile('image')}
                                                        disabled={loading}
                                                    >
                                                        Удалить изображение
                                                    </button>
                                                </div>
                                            )}

                                            {editingLessonData.videoUrl && (
                                                <div className="admin-lesson-media">
                                                    <span className="admin-hint">Видео</span>
                                                    <video
                                                        ref={lessonVideoRef}
                                                        className="admin-lesson-video"
                                                        controls
                                                        preload="metadata"
                                                        src={lessonVideoSrc}
                                                        onLoadedMetadata={handleVideoLoadedMetadata}
                                                        onError={handleVideoError}
                                                    >
                                                        Ваш браузер не поддерживает воспроизведение видео.
                                                    </video>
                                                    <a href={lessonVideoSrc} target="_blank" rel="noreferrer">Открыть видео отдельно</a>
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteLessonFile('video')}
                                                        disabled={loading}
                                                    >
                                                        Удалить видео
                                                    </button>
                                                </div>
                                            )}

                                            {editingLessonData.materialsUrl && (
                                                <div className="admin-lesson-media">
                                                    <span className="admin-hint">Материалы</span>
                                                    <a href={fileUrl(editingLessonData.materialsUrl)} target="_blank" rel="noreferrer">Открыть или скачать материал</a>
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteLessonFile('materials')}
                                                        disabled={loading}
                                                    >
                                                        Удалить материалы
                                                    </button>
                                                </div>
                                            )}
                                        </div>
                                    )}

                                    {!editingLessonData?.imageUrl && (
                                        <FileField
                                            onMessage={setMessage}
                                        label="Изображение урока"
                                        accept="image/png,image/jpeg,image/webp"
                                        onChange={setLessonImageFile}
                                        hint="Форматы: PNG, JPG, WEBP."
                                        currentFile={editingLessonData?.imageUrl}
                                        selectedFile={lessonImageFile}
                                        />
                                    )}

                                    {!editingLessonData?.videoUrl && (
                                        <FileField
                                            onMessage={setMessage}
                                        label="Видео урока"
                                        accept="video/mp4,video/webm,video/quicktime"
                                        onChange={setLessonVideoFile}
                                        hint="Форматы: MP4, WEBM, MOV."
                                        currentFile={editingLessonData?.videoUrl}
                                        selectedFile={lessonVideoFile}
                                        />
                                    )}

                                    <div className="admin-lesson-current-media">
                                        <h3>Материалы урока</h3>

                                        {editingLessonMaterials.map((material, index) => (
                                            <div className="admin-lesson-media" key={material.id ?? `legacy-${index}`}>
                                                <span>{material.fileName || 'Учебный материал'}</span>

                                                {material.downloadUrl && (
                                                    <button
                                                        type="button"
                                                        className="admin-secondary-button"
                                                        onClick={() => downloadPrivateFile(
                                                            material.downloadUrl,
                                                            material.fileName
                                                        ).catch(error => setMessage(error.message))}
                                                    >
                                                        Скачать
                                                    </button>
                                                )}

                                                {material.id != null && (
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteLessonMaterial(material)}
                                                        disabled={loading}
                                                    >
                                                        Удалить этот файл
                                                    </button>
                                                )}
                                            </div>
                                        ))}

                                        <FileField
                                            onMessage={setMessage}
                                            label="Добавить материалы урока"
                                            accept=".pdf,.doc,.docx,.ppt,.pptx,.xls,.xlsx,.txt,.zip"
                                            allowedExtensions={['.pdf', '.doc', '.docx', '.ppt', '.pptx', '.xls', '.xlsx', '.txt', '.zip']}
                                            onChange={setLessonMaterialsFiles}
                                            selectedFile={lessonMaterialsFiles}
                                            multiple
                                        />
                                    </div>

                                    <FormActions
                                        loading={loading}
                                        onCancel={returnToList}
                                        saveLabel={editingLessonId ? 'Сохранить урок' : 'Создать урок'}
                                    />
                                </form>
                            </section>
                        ) : (
                            <>
                                <div className="admin-toolbar">
                                    <button
                                        className="admin-primary-button"
                                        onClick={() => {
                                            resetLessonForm();
                                            openForm();
                                        }}
                                    >
                                        + Добавить урок
                                    </button>
                                </div>

                                <section className="admin-panel">
                                    <label className="admin-field">
                                        Курс
                                        <select
                                            value={courseId}
                                            onChange={event => {
                                                setCourseId(event.target.value);
                                                setLessonId('');
                                            }}
                                        >
                                            <option value="">Выберите курс</option>
                                            {courses.map(course => (
                                                <option key={course.id} value={course.id}>
                                                    {course.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>
                                </section>

                                <SearchField
                                    search={search}
                                    setSearch={setSearch}
                                    placeholder="Найти урок..."
                                />

                                <section className="admin-panel">
                                    {filteredLessons.length === 0 ? (
                                        <p>Уроки не найдены.</p>
                                    ) : (
                                        <div className="admin-items">
                                            {filteredLessons.map(lesson => (
                                                <article className="admin-item" key={lesson.id}>
                                                    <div className="admin-item-content">
                                                        <h4>{lesson.title}</h4>
                                                        <p>{lesson.description}</p>
                                                        <span className="admin-id">
                                                            Урок №{lesson.orderNumber ?? lesson.id}
                                                        </span>
                                                        <p>
                                                            Длительность: {lesson.durationMinutes ?? 45} минут
                                                        </p>
                                                    </div>

                                                    <div className="admin-item-actions">
                                                        <button
                                                            className="admin-secondary-button"
                                                            onClick={() => {
                                                                setLessonId(String(lesson.id));
                                                                setActiveTab('assignments');
                                                                setScreen('list');
                                                            }}
                                                        >
                                                            Задания
                                                        </button>

                                                        <button
                                                            className="admin-secondary-button"
                                                            onClick={() => handleEditLesson(lesson)}
                                                        >
                                                            ✏️ Редактировать
                                                        </button>

                                                        <button
                                                            className="admin-danger-button"
                                                            onClick={() => handleDeleteLesson(lesson)}
                                                            disabled={loading}
                                                        >
                                                            Удалить
                                                        </button>
                                                    </div>
                                                </article>
                                            ))}
                                        </div>
                                    )}
                                </section>
                            </>
                        )}
                    </>
                )}

                {activeTab === 'assignments' && (
                    <>
                        {screen === 'form' ? (
                            <section className="admin-panel admin-editor">
                                <form onSubmit={handleSaveAssignment}>
                                    <label className="admin-field">
                                        Курс
                                        <select
                                            value={courseId}
                                            onChange={event => {
                                                setCourseId(event.target.value);
                                                setLessonId('');
                                            }}
                                            required
                                        >
                                            <option value="">Выберите курс</option>
                                            {courses.map(course => (
                                                <option key={course.id} value={course.id}>
                                                    {course.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="admin-field">
                                        Урок
                                        <select
                                            value={lessonId}
                                            onChange={event => setLessonId(event.target.value)}
                                            disabled={!lessons.length}
                                            required
                                        >
                                            <option value="">Выберите урок</option>
                                            {lessons.map(lesson => (
                                                <option key={lesson.id} value={lesson.id}>
                                                    {lesson.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="admin-field">
                                        Название задания
                                        <input
                                            value={assignmentTitle}
                                            onChange={event => setAssignmentTitle(event.target.value)}
                                            required
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Условие задания
                                        <textarea
                                            value={assignmentDescription}
                                            onChange={event => setAssignmentDescription(event.target.value)}
                                            rows={4}
                                        />
                                    </label>

                                    <label className="admin-field">
                                        Тип задания
                                        <select
                                            value={assignmentType}
                                            onChange={event => setAssignmentType(event.target.value)}
                                        >
                                            <option value="TEXT">Текстовый ответ</option>
                                            <option value="TEST">Тест с вариантами</option>
                                            <option value="MATCHING">Сопоставление</option>
                                            <option value="ESSAY">Развёрнутый ответ (проверяет преподаватель)</option>
                                            <option value="HANDWRITING">Рукописный ответ (проверяет преподаватель)</option>
                                            <option value="FILE_UPLOAD">Файл с ответом (проверяет преподаватель)</option>
                                        </select>
                                    </label>

                                    {assignmentType === 'TEST' && (
    <div className="admin-field admin-visual-constructor">
        <strong>Варианты ответа</strong>
        <span className="admin-hint">Отметьте правильные ответы. Можно выбрать несколько.</span>
        {testOptions.map((option, index) => (
            <div className="admin-constructor-item" key={option.id ?? index}>
                <div className="admin-constructor-row">
                    <input type="checkbox" checked={Boolean(option.correct)}
                        onChange={e => setTestOptions(items => items.map((v, i) => i === index ? {...v, correct: e.target.checked} : v))} />
                    <input value={option.text} placeholder="Текст варианта"
                        onChange={e => setTestOptions(items => items.map((v, i) => i === index ? {...v, text: e.target.value} : v))} />
                    <button type="button" className="secondary-button"
                        onClick={() => setTestOptions(items => items.filter((v, i) => i !== index))}>Удалить</button>
                </div>
                {option.imageUrl && <img className="admin-constructor-preview" src={fileUrl(option.imageUrl)} alt="" />}
                <input type="file" accept="image/*"
                    onChange={e => setTestOptions(items => items.map((v, i) => i === index ? {...v, imageFile: e.target.files?.[0] || null} : v))} />
            </div>
        ))}
        <button type="button" className="secondary-button"
            onClick={() => setTestOptions(items => [...items, {id: Date.now(), text: '', correct: false, imageUrl: '', imageFile: null}])}>+ Добавить вариант</button>
    </div>
)}

{assignmentType === 'MATCHING' && (
    <div className="admin-field admin-visual-constructor">
        <strong>Пары для сопоставления</strong>
        <span className="admin-hint">У каждой стороны может быть текст, изображение или оба элемента.</span>
        {matchingPairs.map((pair, index) => (
            <div className="admin-constructor-item" key={index}>
                <div className="admin-constructor-pair">
                    <div>
                        <label>Левая сторона</label>
                        <input value={pair.leftText} placeholder="Текст"
                            onChange={e => setMatchingPairs(items => items.map((v, i) => i === index ? {...v, leftText: e.target.value} : v))} />
                        {pair.leftImageUrl && <img className="admin-constructor-preview" src={fileUrl(pair.leftImageUrl)} alt="" />}
                        <input type="file" accept="image/*"
                            onChange={e => setMatchingPairs(items => items.map((v, i) => i === index ? {...v, leftImageFile: e.target.files?.[0] || null} : v))} />
                    </div>
                    <div>
                        <label>Правая сторона</label>
                        <input value={pair.rightText} placeholder="Текст"
                            onChange={e => setMatchingPairs(items => items.map((v, i) => i === index ? {...v, rightText: e.target.value} : v))} />
                        {pair.rightImageUrl && <img className="admin-constructor-preview" src={fileUrl(pair.rightImageUrl)} alt="" />}
                        <input type="file" accept="image/*"
                            onChange={e => setMatchingPairs(items => items.map((v, i) => i === index ? {...v, rightImageFile: e.target.files?.[0] || null} : v))} />
                    </div>
                </div>
                <button type="button" className="secondary-button"
                    onClick={() => setMatchingPairs(items => items.filter((v, i) => i !== index))}>Удалить пару</button>
            </div>
        ))}
        <button type="button" className="secondary-button"
            onClick={() => setMatchingPairs(items => [...items, {leftText: '', rightText: '', leftImageUrl: '', rightImageUrl: '', leftImageFile: null, rightImageFile: null}])}>+ Добавить пару</button>
    </div>
)}

{assignmentType === 'TEXT' && (
                                        <label className="admin-field">
                                            Допустимые правильные ответы
                                            <textarea
                                                value={correctAnswers}
                                                onChange={event => setCorrectAnswers(event.target.value)}
                                                placeholder="кот | кошка"
                                                rows={3}
                                                required
                                            />
                                            <span className="admin-hint">
                                                Разделяйте ответы вертикальной чертой: кот | кошка.
                                            </span>
                                        </label>
                                    )}

                                    <label className="admin-field admin-checkbox-field">
                                        <input
                                            type="checkbox"
                                            checked={manualReviewRequired || ['ESSAY', 'HANDWRITING', 'FILE_UPLOAD'].includes(assignmentType)}
                                            disabled={['ESSAY', 'HANDWRITING', 'FILE_UPLOAD'].includes(assignmentType)}
                                            onChange={event => setManualReviewRequired(event.target.checked)}
                                        />
                                        Ответ проверяет преподаватель вручную
                                    </label>

                                    <label className="admin-field">
                                        Порядок задания
                                        <input
                                            type="number"
                                            min="1"
                                            value={assignmentOrder}
                                            onChange={event => setAssignmentOrder(event.target.value)}
                                            required
                                        />
                                    </label>

                                    {editingAssignmentData && (editingAssignmentData.imageUrl || editingAssignmentData.fileUrl) && (
                                        <div className="admin-lesson-current-media">
                                            <h3>Текущие файлы задания</h3>

                                            {editingAssignmentData.imageUrl && (
                                                <div className="admin-lesson-media">
                                                    <span className="admin-hint">Изображение задания</span>
                                                    <img
                                                        className="admin-lesson-image"
                                                        src={fileUrl(editingAssignmentData.imageUrl)}
                                                        alt={`Изображение: ${editingAssignmentData.title}`}
                                                    />
                                                    <a
                                                        href={fileUrl(editingAssignmentData.imageUrl)}
                                                        target="_blank"
                                                        rel="noreferrer"
                                                    >
                                                        Открыть изображение
                                                    </a>
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteAssignmentFile('image')}
                                                        disabled={loading}
                                                    >
                                                        Удалить изображение
                                                    </button>
                                                </div>
                                            )}

                                            {editingAssignmentData.fileUrl && (
                                                <div className="admin-lesson-media">
                                                    <span className="admin-hint">Дополнительный файл</span>
                                                    <span>{editingAssignmentData.fileName || 'Файл задания'}</span>
                                                    <a
                                                        href={fileUrl(editingAssignmentData.fileUrl)}
                                                        target="_blank"
                                                        rel="noreferrer"
                                                    >
                                                        Открыть или скачать файл
                                                    </a>
                                                    <button
                                                        type="button"
                                                        className="admin-danger-button"
                                                        onClick={() => handleDeleteAssignmentFile('file')}
                                                        disabled={loading}
                                                    >
                                                        Удалить файл
                                                    </button>
                                                </div>
                                            )}
                                        </div>
                                    )}

                                    {!editingAssignmentData?.imageUrl && (
                                        <FileField
                                            onMessage={setMessage}
                                            label="Изображение задания"
                                            accept="image/*"
                                            onChange={setImageFile}
                                            selectedFile={imageFile}
                                        />
                                    )}

                                    <div className="admin-lesson-current-media">
                                        <h3>Дополнительные файлы задания</h3>

                                        {editingAssignmentFiles.map(file => (
                                            <div className="admin-lesson-media" key={file.id}>
                                                <span>{file.fileName || 'Файл задания'}</span>

                                                <button
                                                    type="button"
                                                    className="admin-secondary-button"
                                                    onClick={() => downloadPrivateFile(
                                                        `${API_URL}/assignments/${editingAssignmentId}/files/${file.id}/download`,
                                                        file.fileName
                                                    ).catch(error => setMessage(error.message))}
                                                >
                                                    Скачать
                                                </button>

                                                <button
                                                    type="button"
                                                    className="admin-danger-button"
                                                    onClick={() => handleDeleteAssignmentAdditionalFile(file)}
                                                    disabled={loading}
                                                >
                                                    Удалить этот файл
                                                </button>
                                            </div>
                                        ))}

                                        <FileField
                                            onMessage={setMessage}
                                            label="Добавить файлы к заданию"
                                            accept=".pdf,.doc,.docx,.ppt,.pptx,.xls,.xlsx,.txt,.zip,.png,.jpg,.jpeg"
                                            allowedExtensions={['.pdf', '.doc', '.docx', '.ppt', '.pptx', '.xls', '.xlsx', '.txt', '.zip', '.png', '.jpg', '.jpeg']}
                                            onChange={setAssignmentFiles}
                                            selectedFile={assignmentFiles}
                                            multiple
                                        />
                                    </div>

                                    <FormActions
                                        loading={loading}
                                        onCancel={returnToList}
                                        saveLabel={editingAssignmentId ? 'Сохранить задание' : 'Создать задание'}
                                    />
                                </form>
                            </section>
                        ) : (
                            <>
                                <div className="admin-toolbar">
                                    <button
                                        className="admin-primary-button"
                                        onClick={() => {
                                            resetAssignmentForm();
                                            openForm();
                                        }}
                                    >
                                        + Добавить задание
                                    </button>
                                </div>

                                <section className="admin-panel admin-filter-panel">
                                    <label className="admin-field">
                                        Курс
                                        <select
                                            value={courseId}
                                            onChange={event => {
                                                setCourseId(event.target.value);
                                                setLessonId('');
                                            }}
                                        >
                                            <option value="">Выберите курс</option>
                                            {courses.map(course => (
                                                <option key={course.id} value={course.id}>
                                                    {course.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="admin-field">
                                        Урок
                                        <select
                                            value={lessonId}
                                            onChange={event => setLessonId(event.target.value)}
                                            disabled={!courseId || !lessons.length}
                                        >
                                            <option value="">Выберите урок</option>
                                            {lessons.map(lesson => (
                                                <option key={lesson.id} value={lesson.id}>
                                                    {lesson.title}
                                                </option>
                                            ))}
                                        </select>
                                    </label>
                                </section>

                                <SearchField
                                    search={search}
                                    setSearch={setSearch}
                                    placeholder="Найти задание..."
                                />

                                <section className="admin-panel">
                                    {filteredAssignments.length === 0 ? (
                                        <p>Задания не найдены.</p>
                                    ) : (
                                        <div className="admin-items">
                                            {filteredAssignments.map(assignment => (
                                                <article className="admin-item" key={assignment.id}>
                                                    {renderImage(assignment.imageUrl, assignment.title)}

                                                    <div className="admin-item-content">
                                                        <h4>{assignment.title}</h4>
                                                        <p>{assignment.description}</p>

                                                        {assignment.fileUrl && (
                                                            <p>
                                                                Файл:{' '}
                                                                <a
                                                                    href={fileUrl(assignment.fileUrl)}
                                                                    target="_blank"
                                                                    rel="noreferrer"
                                                                >
                                                                    {assignment.fileName || 'Открыть файл задания'}
                                                                </a>
                                                            </p>
                                                        )}

                                                        <span className="admin-id">
                                                            Задание №{assignment.orderNumber ?? assignment.id}
                                                        </span>
                                                    </div>

                                                    <ItemActions
                                                        loading={loading}
                                                        onEdit={() => handleEditAssignment(assignment)}
                                                        onDelete={() => handleDeleteAssignment(assignment)}
                                                    />
                                                </article>
                                            ))}
                                        </div>
                                    )}
                                </section>
                            </>
                        )}
                    </>
                )}
            </main>
        </div>
    );
}

export default AdminPage;
