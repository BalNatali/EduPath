
import { useCallback, useEffect, useMemo, useState } from 'react';
import { downloadPrivateAssignmentFile } from './privateAssignmentFile';
import './AdminAssignmentReview.css';
import { API_URL, SERVER_URL } from './config.js';

const API = `${API_URL}/admin/assignment-reviews`;
const SERVER = SERVER_URL;

const COLUMNS = [
    { id: 'pending', title: 'Новые', endpoint: 'pending' },
    { id: 'in-progress', title: 'В работе', endpoint: 'in-progress' },
    { id: 'checked', title: 'Проверено', endpoint: 'checked' },
];

const ALLOWED_FILE_TYPES =
    '.pdf,.doc,.docx,.ppt,.pptx,.xls,.xlsx,.txt,.png,.jpg,.jpeg,.zip';

// Показываю преподавателю отдельную доску проверки работ учеников.
export default function AdminAssignmentReview() {
    const [itemsByStage, setItemsByStage] = useState({
        pending: [],
        'in-progress': [],
        checked: [],
    });
    const [selected, setSelected] = useState(null);
    const [grade, setGrade] = useState('5');
    const [comment, setComment] = useState('');
    const [teacherFile, setTeacherFile] = useState(null);
    const [subject, setSubject] = useState('');
    const [direction, setDirection] = useState('');
    const [catalogSections, setCatalogSections] = useState([]);
    const [catalogCourses, setCatalogCourses] = useState([]);
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');
    const [message, setMessage] = useState('');

    const request = useCallback(async (url, options = {}) => {
        const token = localStorage.getItem('edupath_token');

        const headers = {
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
            ...(options.headers || {}),
        };

        const response = await fetch(url, {
            ...options,
            headers,
        });

        const contentType = response.headers.get('content-type') || '';
        const data = contentType.includes('application/json')
            ? await response.json()
            : null;

        if (!response.ok) {
            throw new Error(
                data?.message ||
                data?.error ||
                `Ошибка запроса: ${response.status}`
            );
        }

        return data;
    }, []);

    // Загружаю все три этапа доски проверки.
    const load = useCallback(async () => {
        setLoading(true);
        setError('');

        try {
            const results = await Promise.all(
                COLUMNS.map(column => request(`${API}/${column.endpoint}`))
            );
            const [sectionsData, coursesData] = await Promise.all([
                request(`${API_URL}/course-sections`),
                request(`${API_URL}/courses`),
            ]);
            setCatalogSections(Array.isArray(sectionsData) ? sectionsData : []);
            setCatalogCourses(Array.isArray(coursesData) ? coursesData : []);

            setItemsByStage({
                pending: Array.isArray(results[0]) ? results[0] : [],
                'in-progress': Array.isArray(results[1]) ? results[1] : [],
                checked: Array.isArray(results[2]) ? results[2] : [],
            });
        } catch (loadError) {
            setError(
                loadError.message || 'Не удалось загрузить работы.'
            );
        } finally {
            setLoading(false);
        }
    }, [request]);

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (active) load();
        });

        return () => {
            active = false;
        };
    }, [load]);

    const allItems = useMemo(
        () => Object.values(itemsByStage).flat(),
        [itemsByStage]
    );


    const directions = useMemo(
        () => [...new Set([
            ...catalogSections.map(section => section.name),
            ...allItems.map(item => item.direction),
        ].filter(Boolean))].sort(),
        [catalogSections, allItems]
    );

    const availableCourses = useMemo(
        () => catalogCourses.filter(course =>
            !direction || course.section?.name === direction
        ).sort((a, b) => (a.title || '').localeCompare(b.title || '', 'ru')),
        [catalogCourses, direction]
    );

    const filteredItems = useMemo(() => {
        const result = {};

        for (const column of COLUMNS) {
            result[column.id] = itemsByStage[column.id].filter(item =>
                (!subject || item.subject === subject) &&
                (!direction || item.direction === direction)
            );
        }

        return result;
    }, [itemsByStage, subject, direction]);

    function openReview(item) {
        setSelected(item);
        setGrade(String(item.teacherGrade || 5));
        setComment(item.teacherComment || '');
        setTeacherFile(null);
        setError('');
        setMessage('');
    }

    // Перевожу работу из очереди в этап «В работе».
    async function startReview(item) {
        setSaving(true);
        setError('');
        setMessage('');

        try {
            await request(`${API}/${item.id}/start`, {
                method: 'PUT',
            });

            setMessage('Работа взята в работу.');
            await load();
        } catch (startError) {
            setError(
                startError.message || 'Не удалось взять работу в работу.'
            );
        } finally {
            setSaving(false);
        }
    }

    // Загружаю файл с обратной связью.
    async function uploadTeacherFile(attemptId) {
        if (!teacherFile) return;

        const formData = new FormData();
        formData.append('file', teacherFile);

        await request(`${API}/${attemptId}/teacher-file`, {
            method: 'POST',
            body: formData,
        });
    }

    // Сохраняю оценку и комментарий ученику.
    async function submitReview(event) {
        event.preventDefault();

        if (!selected) return;

        if (!comment.trim()) {
            setError(
                'Перед завершением проверки добавьте комментарий ученику.'
            );
            return;
        }

        setSaving(true);
        setError('');
        setMessage('');

        try {
            if (teacherFile) {
                await uploadTeacherFile(selected.id);
            }

            await request(`${API}/${selected.id}/review`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    grade: Number(grade),
                    comment: comment.trim(),
                }),
            });

            setSelected(null);
            setTeacherFile(null);
            setMessage(
                'Проверка сохранена. Результат доступен ученику в личном кабинете.'
            );

            await load();
        } catch (reviewError) {
            setError(
                reviewError.message || 'Не удалось сохранить проверку.'
            );
        } finally {
            setSaving(false);
        }
    }

    function openFile(url, name) {
        if (!url) return null;

        const href = /^https?:\/\//i.test(url)
            ? url
            : `${SERVER}${url.startsWith('/') ? url : `/${url}`}`;

        return (
            <a
                href={href}
                target="_blank"
                rel="noreferrer"
                className="assignment-review__file-link"
            >
                📎 {name || 'Открыть файл'}
            </a>
        );
    }

    function openPrivateFile(attemptId, fileType, name) {
        if (!attemptId) return null;

        return (
            <a
                href="#"
                className="assignment-review__file-link"
                onClick={event => {
                    event.preventDefault();
                    downloadPrivateAssignmentFile(
                        attemptId,
                        fileType,
                        name
                    ).catch(error => {
                        window.alert(
                            error.message || 'Не удалось скачать файл.'
                        );
                    });
                }}
            >
                📎 {name || 'Открыть файл'}
            </a>
        );
    }

    function renderAnswer(item) {
        const answer = String(item.submittedAnswer || '');

        if (answer.startsWith('/uploads/assignments/files/')) {
            return openPrivateFile(
                item.id,
                'submission',
                'Открыть файл ученика'
            );
        }

        const isFile =
            /^https?:\/\//i.test(answer) ||
            answer.startsWith('/uploads/');

        if (isFile) {
            return openFile(answer, 'Открыть файл ученика');
        }

        return (
            <div className="assignment-review__answer-text">
                {answer || 'Ответ не приложен'}
            </div>
        );
    }

    function renderCard(item, stage) {
        return (
            <article
                key={item.id}
                className="assignment-review__card"
            >
                <div className="assignment-review__card-title">
                    <strong>
                        {item.assignmentTitle || 'Задание'}
                    </strong>

                    <span className="assignment-review__muted">
                        №{item.id}
                    </span>
                </div>

                <div className="assignment-review__muted">
                    {item.subject || 'Предмет не указан'}
                    {item.direction ? ` · ${item.direction}` : ''}
                </div>

                <p className="assignment-review__small-line">
                    <b>Урок:</b> {item.lessonTitle || '—'}
                </p>

                <p className="assignment-review__small-line">
                    <b>Ученик:</b> {item.studentName || '—'}
                </p>

                <div className="assignment-review__answer-box">
                    <strong>Ответ ученика</strong>
                    {renderAnswer(item)}
                </div>

                {item.assignmentFileUrl && (
                    <div>
                        {openFile(
                            item.assignmentFileUrl,
                            item.assignmentFileName || 'Материал задания'
                        )}
                    </div>
                )}

                {item.teacherFileUrl && (
                    <div>
                        {openPrivateFile(
                            item.id,
                            'teacher',
                            item.teacherFileName || 'Файл преподавателя'
                        )}
                    </div>
                )}

                {stage === 'checked' && (
                    <div className="assignment-review__checked-box">
                        <strong>
                            Оценка: {item.teacherGrade ?? '—'}/5
                        </strong>

                        <p className="assignment-review__checked-comment">
                            {item.teacherComment || 'Комментарий отсутствует'}
                        </p>

                        <small className="assignment-review__muted">
                            Проверил: {item.reviewedBy || '—'}
                            {item.reviewedAt
                                ? ` · ${new Date(item.reviewedAt).toLocaleString('ru-RU')}`
                                : ''}
                        </small>
                    </div>
                )}

                {stage === 'pending' && (
                    <button
                        type="button"
                        disabled={saving}
                        onClick={() => startReview(item)}
                        className="assignment-review__button assignment-review__button--primary"
                    >
                        Взять в работу
                    </button>
                )}

                {stage === 'in-progress' && (
                    <button
                        type="button"
                        disabled={saving}
                        onClick={() => openReview(item)}
                        className="assignment-review__button assignment-review__button--primary"
                    >
                        Проверить работу
                    </button>
                )}
            </article>
        );
    }

    return (
        <section className="assignment-review">
            <div className="assignment-review__header">
                <div>
                    <h2 className="assignment-review__title">
                        Проверка домашних заданий
                    </h2>

                    <p className="assignment-review__description">
                        Новые ответы автоматически попадают сюда,
                        если заданию назначена ручная проверка.
                    </p>
                </div>

                <button
                    type="button"
                    onClick={load}
                    disabled={loading}
                    className="assignment-review__button assignment-review__button--secondary"
                >
                    Обновить ↻
                </button>
            </div>

            <div className="assignment-review__filters">
                <select
                    value={direction}
                    onChange={event => {
                        setDirection(event.target.value);
                        setSubject('');
                    }}
                    className="assignment-review__filter"
                >
                    <option value="">Все направления</option>
                    {directions.map(value => (
                        <option key={value} value={value}>{value}</option>
                    ))}
                </select>

                <select
                    value={subject}
                    onChange={event => setSubject(event.target.value)}
                    className="assignment-review__filter"
                >
                    <option value="">Все курсы</option>
                    {availableCourses.map(course => (
                        <option key={course.id} value={course.title}>{course.title}</option>
                    ))}
                </select>

                {(subject || direction) && (
                    <button
                        type="button"
                        onClick={() => {
                            setSubject('');
                            setDirection('');
                        }}
                        className="assignment-review__button assignment-review__button--secondary"
                    >
                        Сбросить фильтры
                    </button>
                )}
            </div>

            {message && (
                <div
                    role="status"
                    className="assignment-review__message assignment-review__message--success"
                >
                    {message}
                </div>
            )}

            {error && !selected && (
                <div
                    role="alert"
                    className="assignment-review__message assignment-review__message--error"
                >
                    {error}
                </div>
            )}

            {loading && (
                <p className="assignment-review__loading">
                    Загружаю работы…
                </p>
            )}

            <div className="assignment-review__board-scroll">
                <div className="assignment-review__board">
                    {COLUMNS.map(column => (
                        <section
                            key={column.id}
                            className="assignment-review__column"
                        >
                            <div className="assignment-review__column-header">
                                <h3>{column.title}</h3>

                                <span className="assignment-review__count">
                                    {filteredItems[column.id].length}
                                </span>
                            </div>

                            <div className="assignment-review__column-cards">
                                {!loading &&
                                    filteredItems[column.id].length === 0 && (
                                        <div className="assignment-review__empty">
                                            В этом этапе пока нет работ.
                                        </div>
                                    )}

                                {filteredItems[column.id].map(item =>
                                    renderCard(item, column.id)
                                )}
                            </div>
                        </section>
                    ))}
                </div>
            </div>

            {selected && (
                <div className="assignment-review__modal-overlay">
                    <form
                        onSubmit={submitReview}
                        className="assignment-review__modal"
                    >
                        <h2 className="assignment-review__modal-title">
                            Проверка работы
                        </h2>

                        <strong>
                            {selected.assignmentTitle}
                        </strong>

                        <p className="assignment-review__muted">
                            Ученик: {selected.studentName || '—'}
                        </p>

                        <div className="assignment-review__modal-answer">
                            {renderAnswer(selected)}
                        </div>

                        {selected.assignmentFileUrl && (
                            <div>
                                {openFile(
                                    selected.assignmentFileUrl,
                                    selected.assignmentFileName || 'Материал задания'
                                )}
                            </div>
                        )}

                        <label className="assignment-review__field">
                            Оценка

                            <select
                                value={grade}
                                onChange={event => setGrade(event.target.value)}
                                className="assignment-review__input"
                                required
                            >
                                {[5, 4, 3, 2, 1].map(value => (
                                    <option key={value} value={value}>
                                        {value}
                                    </option>
                                ))}
                            </select>
                        </label>

                        <label className="assignment-review__field">
                            Комментарий ученику

                            <textarea
                                value={comment}
                                onChange={event => setComment(event.target.value)}
                                rows={5}
                                maxLength={2000}
                                required
                                className="assignment-review__input assignment-review__textarea"
                                placeholder="Напишите, что получилось хорошо и что нужно исправить…"
                            />
                        </label>

                        <label className="assignment-review__field">
                            Файл с обратной связью (необязательно)

                            <input
                                type="file"
                                accept={ALLOWED_FILE_TYPES}
                                onChange={event =>
                                    setTeacherFile(
                                        event.target.files?.[0] || null
                                    )
                                }
                                className="assignment-review__input assignment-review__file-input"
                            />
                        </label>

                        {teacherFile && (
                            <p className="assignment-review__muted">
                                Выбран файл: {teacherFile.name}
                            </p>
                        )}

                        {error && (
                            <div
                                role="alert"
                                className="assignment-review__message assignment-review__message--error"
                            >
                                {error}
                            </div>
                        )}

                        <div className="assignment-review__modal-actions">
                            <button
                                type="button"
                                onClick={() => setSelected(null)}
                                disabled={saving}
                                className="assignment-review__button assignment-review__button--secondary"
                            >
                                Отмена
                            </button>

                            <button
                                type="submit"
                                disabled={saving || !comment.trim()}
                                className="assignment-review__button assignment-review__button--primary"
                            >
                                {saving ? 'Сохраняю…' : 'Завершить проверку'}
                            </button>
                        </div>
                    </form>
                </div>
            )}
        </section>
    );
}
