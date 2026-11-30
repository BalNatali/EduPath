import { useCallback, useEffect, useMemo, useState } from 'react';
import './AdminDiagnosticResults.css';
import { API_URL } from './config.js';


const LEVEL_NAMES = {
    BEGINNER: 'Начальный',
    INTERMEDIATE: 'Средний',
    ADVANCED: 'Продвинутый'
};

export default function AdminDiagnosticResults({ request }) {
    const [results, setResults] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [search, setSearch] = useState('');
    const [section, setSection] = useState('all');

    const loadResults = useCallback(async () => {
        setLoading(true);
        setError('');

        try {
            const data = await request(`${API_URL}/admin/diagnostic-results`);
            setResults(Array.isArray(data) ? data : []);
        } catch (err) {
            setError(`Не удалось загрузить историю: ${err.message}`);
        } finally {
            setLoading(false);
        }
    }, [request]);

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (active) loadResults();
        });

        return () => {
            active = false;
        };
    }, [loadResults]);

    const sections = useMemo(() => {
        const unique = new Map();
        results.forEach(item => {
            if (item.sectionId != null) {
                unique.set(String(item.sectionId), item.sectionName);
            }
        });
        return [...unique.entries()];
    }, [results]);

    const filtered = useMemo(() => {
        const query = search.trim().toLowerCase();

        return results.filter(item => {
            const matchesSection =
                section === 'all' || String(item.sectionId) === section;

            const text = [
                item.studentName,
                item.studentEmail,
                item.sectionName,
                item.testTitle,
                item.knowledgeLevel,
                ...(item.recommendedCourses || []).map(course => course.title)
            ].join(' ').toLowerCase();

            return matchesSection && (!query || text.includes(query));
        });
    }, [results, search, section]);

    const formatDate = value => {
        if (!value) return '—';
        const date = new Date(value);
        return Number.isNaN(date.getTime())
            ? '—'
            : date.toLocaleString('ru-RU');
    };

    return (
        <section className="adr">
            <div className="adr__header">
                <div>
                    <h2>Результаты диагностики</h2>
                    <p>
                        История прохождения тестов, уровни знаний и сохранённые
                        рекомендации для каждого ученика.
                    </p>
                </div>
                <button
                    className="adr__refresh"
                    onClick={loadResults}
                    disabled={loading}
                >
                    Обновить
                </button>
            </div>

            <div className="adr__summary">
                <div className="adr__summary-card">
                    <span>Всего прохождений</span>
                    <strong>{results.length}</strong>
                </div>
                <div className="adr__summary-card">
                    <span>Учеников</span>
                    <strong>
                        {new Set(results.map(item => item.studentId)).size}
                    </strong>
                </div>
                <div className="adr__summary-card">
                    <span>Средний результат</span>
                    <strong>
                        {results.length
                            ? Math.round(
                                results.reduce(
                                    (sum, item) => sum + (item.scorePercent || 0),
                                    0
                                ) / results.length
                            ) + '%'
                            : '—'}
                    </strong>
                </div>
            </div>

            <div className="adr__filters">
                <input
                    type="search"
                    value={search}
                    onChange={event => setSearch(event.target.value)}
                    placeholder="Поиск по ученику, тесту или курсу"
                />
                <select
                    value={section}
                    onChange={event => setSection(event.target.value)}
                >
                    <option value="all">Все направления</option>
                    {sections.map(([id, name]) => (
                        <option key={id} value={id}>{name}</option>
                    ))}
                </select>
            </div>

            {error && <div className="adr__error">{error}</div>}
            {loading && <div className="adr__empty">Загружаю результаты...</div>}

            {!loading && !error && filtered.length === 0 && (
                <div className="adr__empty">
                    {results.length
                        ? 'По выбранным условиям результаты не найдены.'
                        : 'Пока нет сохранённых результатов диагностики.'}
                </div>
            )}

            {!loading && filtered.length > 0 && (
                <div className="adr__list">
                    {filtered.map(item => (
                        <article className="adr__item" key={item.id}>
                            <div className="adr__item-header">
                                <div>
                                    <h3>{item.studentName || 'Ученик'}</h3>
                                    <span>{item.studentEmail || '—'}</span>
                                </div>
                                <strong className="adr__score">
                                    {item.scorePercent ?? 0}%
                                </strong>
                            </div>

                            <div className="adr__details">
                                <div>
                                    <span>Диагностика</span>
                                    <strong>{item.testTitle || 'Старый результат'}</strong>
                                </div>
                                <div>
                                    <span>Направление</span>
                                    <strong>{item.sectionName || '—'}</strong>
                                </div>
                                <div>
                                    <span>Возраст на момент прохождения</span>
                                    <strong>
                                        {item.age != null ? `${item.age} лет` : 'Не указан'}
                                    </strong>
                                </div>
                                <div>
                                    <span>Правильных ответов</span>
                                    <strong>
                                        {item.correctAnswers ?? 0} из {item.totalQuestions ?? 0}
                                    </strong>
                                </div>
                                <div>
                                    <span>Уровень знаний</span>
                                    <strong>
                                        {LEVEL_NAMES[item.knowledgeLevel] || item.knowledgeLevel || '—'}
                                    </strong>
                                </div>
                                <div>
                                    <span>Дата прохождения</span>
                                    <strong>{formatDate(item.completedAt)}</strong>
                                </div>
                            </div>

                            <div className="adr__recommendations">
                                <span>Рекомендованные курсы на момент прохождения</span>
                                {item.recommendedCourses?.length ? (
                                    <ul>
                                        {item.recommendedCourses.map((course, index) => (
                                            <li key={`${course.id}-${index}`}>
                                                {course.title}
                                            </li>
                                        ))}
                                    </ul>
                                ) : (
                                    <p>Курсы не были рекомендованы.</p>
                                )}
                            </div>
                        </article>
                    ))}
                </div>
            )}
        </section>
    );
}
