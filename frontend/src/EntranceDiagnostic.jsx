import { useEffect, useState } from 'react';
import './EntranceDiagnostic.css';
import { API_URL } from './config.js';

const API = API_URL;

// Провожу входную диагностику и сохраняю результат выбранного теста.
export default function EntranceDiagnostic({ onComplete }) {
    const [sections, setSections] = useState([]);
    const [sectionId, setSectionId] = useState('');
    const [age, setAge] = useState('');
    const [tests, setTests] = useState([]);
    const [selectedTest, setSelectedTest] = useState(null);
    const [questions, setQuestions] = useState([]);
    const [answers, setAnswers] = useState({});
    const [currentIndex, setCurrentIndex] = useState(0);
    const [result, setResult] = useState(null);
    const [stage, setStage] = useState('intro');
    const [loadingSections, setLoadingSections] = useState(true);
    const [loadingTests, setLoadingTests] = useState(false);
    const [loadingQuestions, setLoadingQuestions] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    function authHeaders() {
        const token = localStorage.getItem('edupath_token');
        return token ? { Authorization: `Bearer ${token}` } : {};
    }

    async function readResponse(response, fallback) {
        const data = await response.json().catch(() => null);

        if (!response.ok) {
            throw new Error(data?.message || data?.error || fallback);
        }

        return data;
    }

    useEffect(() => {
        let cancelled = false;

        async function loadSections() {
            try {
                const response = await fetch(`${API}/course-sections`, {
                    headers: authHeaders()
                });
                const data = await readResponse(
                    response,
                    'Не удалось загрузить направления'
                );

                if (!cancelled) {
                    const list = Array.isArray(data) ? data : [];
                    setSections(list);
                    if (list.length) setSectionId(String(list[0].id));
                }
            } catch (e) {
                if (!cancelled) setError(e.message);
            } finally {
                if (!cancelled) setLoadingSections(false);
            }
        }

        loadSections();

        return () => {
            cancelled = true;
        };
    }, []);

    const currentQuestion = questions[currentIndex];
    const answeredCount = questions.filter(question =>
        Object.prototype.hasOwnProperty.call(answers, question.id)
    ).length;

    async function startDiagnostic(event) {
        event.preventDefault();
        setError('');

        const numericAge = Number(age);

        if (!Number.isInteger(numericAge) || numericAge < 5 || numericAge > 100) {
            setError('Укажи целый возраст от 5 до 100 лет.');
            return;
        }

        if (!sectionId) {
            setError('Выбери направление обучения.');
            return;
        }

        setLoadingTests(true);

        try {
            const response = await fetch(
                `${API}/diagnostic/tests?sectionId=${encodeURIComponent(sectionId)}`,
                { headers: authHeaders() }
            );

            const data = await readResponse(
                response,
                'Не удалось загрузить список диагностик'
            );

            const list = Array.isArray(data) ? data : [];
            setTests(list);
            setSelectedTest(null);

            if (!list.length) {
                setError('В этом направлении пока нет активных диагностик.');
                return;
            }

            setStage('tests');
        } catch (e) {
            setError(e.message);
        } finally {
            setLoadingTests(false);
        }
    }

    async function chooseTest(test) {
        setError('');
        setLoadingQuestions(true);

        try {
            const response = await fetch(
                `${API}/diagnostic/questions?testId=${encodeURIComponent(test.id)}&sectionId=${encodeURIComponent(sectionId)}`,
                { headers: authHeaders() }
            );

            const data = await readResponse(
                response,
                'Не удалось загрузить вопросы диагностики'
            );

            const list = Array.isArray(data) ? data : [];

            if (!list.length) {
                throw new Error('В выбранной диагностике пока нет активных вопросов.');
            }

            setSelectedTest(test);
            setQuestions(list);
            setAnswers({});
            setCurrentIndex(0);
            setResult(null);
            setStage('quiz');
        } catch (e) {
            setError(e.message);
        } finally {
            setLoadingQuestions(false);
        }
    }

    function selectAnswer(questionId, optionIndex) {
        setAnswers(current => ({
            ...current,
            [questionId]: optionIndex
        }));
        setError('');
    }

    function goBack() {
        if (currentIndex > 0) {
            setCurrentIndex(index => index - 1);
            setError('');
        } else {
            setStage('tests');
            setError('');
        }
    }

    async function submit() {
        if (!questions.length || !selectedTest) return;

        if (questions.some(question =>
            !Object.prototype.hasOwnProperty.call(answers, question.id)
        )) {
            setError('Ответь на каждый вопрос или выбери «Не знаю».');
            return;
        }

        setLoading(true);
        setError('');

        try {
            const response = await fetch(`${API}/diagnostic/results`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    ...authHeaders()
                },
                body: JSON.stringify({
                    testId: selectedTest.id,
                    sectionId: Number(sectionId),
                    age: Number(age),
                    answers: questions.map(question => ({
                        questionId: question.id,
                        selectedOption: answers[question.id]
                    }))
                })
            });

            const data = await readResponse(
                response,
                'Не удалось сохранить результат'
            );

            setResult(data);
            setStage('result');
            onComplete?.();
        } catch (e) {
            setError(e.message);
        } finally {
            setLoading(false);
        }
    }

    function goNext() {
        if (!currentQuestion ||
            !Object.prototype.hasOwnProperty.call(answers, currentQuestion.id)) {
            setError('Выбери ответ или вариант «Не знаю».');
            return;
        }

        setError('');

        if (currentIndex < questions.length - 1) {
            setCurrentIndex(index => index + 1);
        } else {
            submit();
        }
    }

    function restart() {
        setQuestions([]);
        setAnswers({});
        setCurrentIndex(0);
        setResult(null);
        setSelectedTest(null);
        setError('');
        setStage('tests');
    }

    if (loadingSections) {
        return (
            <section className="diagnostic-shell">
                <div className="diagnostic-loading">Загружаю направления обучения…</div>
            </section>
        );
    }

    if (stage === 'result' && result) {
        const levels = {
            BEGINNER: 'Начальный',
            INTERMEDIATE: 'Средний',
            ADVANCED: 'Продвинутый'
        };

        const topicStats = (() => {
            try {
                return JSON.parse(result.topicResultsJson || '{}');
            } catch {
                return {};
            }
        })();

        const recommendedCourses = Array.isArray(result.recommendedCourses)
            ? result.recommendedCourses
            : [];

        return (
            <section className="diagnostic-shell">
                <div className="diagnostic-result">
                    <div className="diagnostic-result-mark">
                        <span>✓</span>
                    </div>

                    <span className="diagnostic-eyebrow">ДИАГНОСТИКА ЗАВЕРШЕНА</span>
                    <h1>Твоя отправная точка</h1>
                    <p className="diagnostic-subtitle">
                        {result.testTitle || selectedTest?.title || 'Результат диагностики'}
                    </p>

                    <div className="diagnostic-score-card">
                        <div className="diagnostic-score-value">{result.scorePercent}%</div>
                        <div className="diagnostic-score-caption">Правильных ответов</div>
                        <div className="diagnostic-score-track">
                            <div
                                className="diagnostic-score-fill"
                                style={{ width: `${result.scorePercent}%` }}
                            />
                        </div>
                        <div className="diagnostic-score-details">
                            {result.correctAnswers} из {result.totalQuestions} вопросов
                        </div>
                    </div>

                    <div className="diagnostic-result-facts">
                        <div>
                            <span>Возраст</span>
                            <strong>{result.age ?? age} лет</strong>
                        </div>
                        <div>
                            <span>Стартовый уровень</span>
                            <strong>{levels[result.knowledgeLevel] || result.knowledgeLevel}</strong>
                        </div>
                    </div>

                    {Object.keys(topicStats).length > 0 && (
                        <div className="diagnostic-topics">
                            <h2>Результаты по темам</h2>
                            {Object.entries(topicStats).map(([topic, stats]) => (
                                <div className="diagnostic-topic-row" key={topic}>
                                    <span>{topic}</span>
                                    <strong>{stats.correct} из {stats.total}</strong>
                                </div>
                            ))}
                        </div>
                    )}

                    <div className="diagnostic-recommendation">
                        <span className="diagnostic-eyebrow">СЛЕДУЮЩИЙ ШАГ</span>
                        {recommendedCourses.length > 0 ? (
                            <>
                                <h2>Рекомендуемые курсы</h2>
                                {recommendedCourses.map(course => (
                                    <p key={course.id}>{course.title}</p>
                                ))}
                            </>
                        ) : result.recommendedCourseTitle ? (
                            <>
                                <h2>Рекомендуемый курс</h2>
                                <p>{result.recommendedCourseTitle}</p>
                            </>
                        ) : (
                            <>
                                <h2>Маршрут пока не настроен</h2>
                                <p>
                                    Курс для твоего возраста и стартового уровня пока не настроен.
                                    Результат диагностики сохранён.
                                </p>
                            </>
                        )}
                    </div>

                    <button className="diagnostic-primary" onClick={restart}>
                        Выбрать другую диагностику
                    </button>
                </div>
            </section>
        );
    }

    if (stage === 'intro') {
        return (
            <section className="diagnostic-shell">
                <div className="diagnostic-intro">
                    <div className="diagnostic-intro-top">
                        <span className="diagnostic-eyebrow">АДАПТИВНОЕ ОБУЧЕНИЕ</span>
                        <span className="diagnostic-time">КОРОТКАЯ ДИАГНОСТИКА</span>
                    </div>

                    <div className="diagnostic-intro-content">
                        <div className="diagnostic-symbol" aria-hidden="true">
                            <span>↗</span>
                        </div>
                        <h1>Начнём с твоего уровня</h1>
                        <p className="diagnostic-subtitle">
                            Несколько вопросов помогут понять, что ты уже знаешь,
                            и подобрать подходящий курс.
                        </p>

                        <form onSubmit={startDiagnostic} className="diagnostic-form">
                            <label className="diagnostic-field">
                                <span>Сколько тебе лет?</span>
                                <input
                                    type="number"
                                    min="5"
                                    max="100"
                                    step="1"
                                    value={age}
                                    onChange={event => setAge(event.target.value)}
                                    placeholder="Например, 12"
                                    required
                                />
                                <small>Укажи количество полных лет</small>
                            </label>

                            <label className="diagnostic-field">
                                <span>Что будем изучать?</span>
                                <select
                                    value={sectionId}
                                    onChange={event => setSectionId(event.target.value)}
                                    required
                                >
                                    <option value="">Выбери направление</option>
                                    {sections.map(item => (
                                        <option key={item.id} value={item.id}>
                                            {item.name}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            {error && <p className="diagnostic-error" role="alert">{error}</p>}

                            <button
                                className="diagnostic-primary"
                                type="submit"
                                disabled={loadingTests || !sections.length}
                            >
                                {loadingTests ? 'Загружаю диагностики…' : 'Выбрать тест'}
                                <span aria-hidden="true">→</span>
                            </button>
                        </form>
                    </div>

                    <div className="diagnostic-intro-footer">
                        <span>Без оценок и стресса</span>
                        <span>Результат поможет выбрать уровень обучения</span>
                    </div>
                </div>
            </section>
        );
    }

    if (stage === 'tests') {
        return (
            <section className="diagnostic-shell">
                <div className="diagnostic-intro">
                    <div className="diagnostic-intro-top">
                        <span className="diagnostic-eyebrow">ВЫБОР ДИАГНОСТИКИ</span>
                        <span className="diagnostic-time">
                            {sections.find(item => String(item.id) === String(sectionId))?.name}
                        </span>
                    </div>

                    <div className="diagnostic-intro-content">
                        <h1>Какой тест пройдём?</h1>
                        <p className="diagnostic-subtitle">
                            Выбери диагностику. Результат каждого теста сохраняется отдельно.
                        </p>

                        <div className="diagnostic-test-list">
                            {tests.map((test, index) => (
                                <button
                                    type="button"
                                    className="diagnostic-test-option"
                                    key={test.id}
                                    onClick={() => chooseTest(test)}
                                    disabled={loadingQuestions}
                                >
                                    <span className="diagnostic-test-number">
                                        {String(index + 1).padStart(2, '0')}
                                    </span>
                                    <span className="diagnostic-test-name">{test.title}</span>
                                    <span className="diagnostic-test-arrow">→</span>
                                </button>
                            ))}
                        </div>

                        {loadingQuestions && (
                            <p className="diagnostic-loading">Загружаю вопросы…</p>
                        )}

                        {error && <p className="diagnostic-error" role="alert">{error}</p>}

                        <button
                            type="button"
                            className="diagnostic-back diagnostic-test-back"
                            onClick={() => {
                                setError('');
                                setStage('intro');
                            }}
                            disabled={loadingQuestions}
                        >
                            ← Изменить направление или возраст
                        </button>
                    </div>
                </div>
            </section>
        );
    }

    return (
        <section className="diagnostic-shell">
            <div className="diagnostic-quiz">
                <div className="diagnostic-quiz-top">
                    <button
                        type="button"
                        className="diagnostic-back"
                        onClick={goBack}
                        disabled={loading}
                    >
                        <span aria-hidden="true">←</span> К списку тестов
                    </button>
                    <span className="diagnostic-step">
                        ВОПРОС {currentIndex + 1} ИЗ {questions.length}
                    </span>
                </div>

                <div
                    className="diagnostic-progress"
                    role="progressbar"
                    aria-valuenow={currentIndex + 1}
                    aria-valuemin={1}
                    aria-valuemax={questions.length}
                    aria-label="Прогресс диагностики"
                >
                    <div
                        className="diagnostic-progress-fill"
                        style={{ width: `${((currentIndex + 1) / questions.length) * 100}%` }}
                    />
                </div>

                <div className="diagnostic-quiz-meta">
                    <span>{selectedTest?.title || currentQuestion?.topic || 'Проверка знаний'}</span>
                    <span>{answeredCount} из {questions.length} отвечено</span>
                </div>

                {currentQuestion && (
                    <div className="diagnostic-question" key={currentQuestion.id}>
                        <h1>{currentQuestion.text}</h1>
                        <p>Выбери один вариант ответа</p>

                        <div className="diagnostic-options">
                            {(currentQuestion.options || []).map((option, index) => (
                                <button
                                    type="button"
                                    key={index}
                                    className={`diagnostic-option ${
                                        answers[currentQuestion.id] === index ? 'is-selected' : ''
                                    }`}
                                    onClick={() => selectAnswer(currentQuestion.id, index)}
                                    aria-pressed={answers[currentQuestion.id] === index}
                                    disabled={loading}
                                >
                                    <span className="diagnostic-option-marker">
                                        {String.fromCharCode(65 + index)}
                                    </span>
                                    <span>{option}</span>
                                    <span className="diagnostic-option-check" aria-hidden="true">
                                        {answers[currentQuestion.id] === index ? '✓' : ''}
                                    </span>
                                </button>
                            ))}

                            <button
                                type="button"
                                className={`diagnostic-option diagnostic-unknown ${
                                    answers[currentQuestion.id] === -1 ? 'is-selected' : ''
                                }`}
                                onClick={() => selectAnswer(currentQuestion.id, -1)}
                                aria-pressed={answers[currentQuestion.id] === -1}
                                disabled={loading}
                            >
                                <span className="diagnostic-option-marker">?</span>
                                <span>Не знаю</span>
                                <span className="diagnostic-option-check" aria-hidden="true">
                                    {answers[currentQuestion.id] === -1 ? '✓' : ''}
                                </span>
                            </button>
                        </div>
                    </div>
                )}

                {error && <p className="diagnostic-error" role="alert">{error}</p>}

                <div className="diagnostic-quiz-footer">
                    <span className="diagnostic-footer-note">
                        Можно выбрать «Не знаю» — это тоже ответ.
                    </span>
                    <button
                        type="button"
                        className="diagnostic-primary diagnostic-next"
                        onClick={goNext}
                        disabled={
                            loading ||
                            !currentQuestion ||
                            !Object.prototype.hasOwnProperty.call(answers, currentQuestion.id)
                        }
                    >
                        {loading
                            ? 'Проверяю…'
                            : currentIndex === questions.length - 1
                                ? 'Завершить'
                                : 'Далее'}
                        {!loading && <span aria-hidden="true">→</span>}
                    </button>
                </div>
            </div>
        </section>
    );
}
