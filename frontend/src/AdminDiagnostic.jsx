import { useCallback, useEffect, useState } from 'react';
import './AdminDiagnostic.css';
import { API_URL } from './config.js';



const createQuestion = (order = 1) => ({
    id: `question-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    topic: '',
    text: '',
    options: ['', ''],
    correctOption: 0,
    sortOrder: order,
    active: true
});

const createTest = () => ({
    id: null,
    sectionId: '',
    title: '',
    active: true,
    beginnerMaxPercent: 40,
    intermediateMaxPercent: 75,
    questions: [createQuestion()]
});

function normalizeTest(test) {
    return {
        ...createTest(),
        ...test,
        sectionId: String(test.sectionId ?? ''),
        questions: Array.isArray(test.questions) && test.questions.length
            ? test.questions.map((question, index) => ({
                ...question,
                id: question.id || `question-${index + 1}`,
                topic: question.topic || '',
                text: question.text || '',
                options: Array.isArray(question.options) && question.options.length >= 2
                    ? question.options
                    : ['', ''],
                correctOption: Number(question.correctOption ?? 0),
                sortOrder: Number(question.sortOrder ?? index + 1),
                active: question.active !== false
            }))
            : [createQuestion()]
    };
}

export default function AdminDiagnostic({ request, sections = [] }) {
    const [tests, setTests] = useState([]);
    const [form, setForm] = useState(null);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [message, setMessage] = useState('');
    const [error, setError] = useState('');

    const loadTests = useCallback(async () => {
        setLoading(true);
        setError('');
        try {
            const data = await request(`${API_URL}/admin/diagnostics`);
            setTests(Array.isArray(data) ? data : []);
        } catch (err) {
            setError(`Не удалось загрузить диагностики: ${err.message}`);
        } finally {
            setLoading(false);
        }
    }, [request]);

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (active) loadTests();
        });

        return () => {
            active = false;
        };
    }, [loadTests]);


    const updateForm = (field, value) => {
        setForm(current => ({ ...current, [field]: value }));
    };

    const startNew = () => {
        setMessage('');
        setError('');
        setForm(createTest());
    };

    const editTest = async (test) => {
        setMessage('');
        setError('');
        try {
            const fullTest = await request(`${API_URL}/admin/diagnostics/${test.id}`);
            setForm(normalizeTest(fullTest));
        } catch (err) {
            setError(`Не удалось открыть диагностику: ${err.message}`);
        }
    };

    const updateQuestion = (index, field, value) => {
        setForm(current => ({
            ...current,
            questions: current.questions.map((question, questionIndex) =>
                questionIndex === index
                    ? { ...question, [field]: value }
                    : question
            )
        }));
    };

    const updateOption = (questionIndex, optionIndex, value) => {
        setForm(current => ({
            ...current,
            questions: current.questions.map((question, index) =>
                index === questionIndex
                    ? {
                        ...question,
                        options: question.options.map((option, i) =>
                            i === optionIndex ? value : option
                        )
                    }
                    : question
            )
        }));
    };

    const addOption = (questionIndex) => {
        setForm(current => ({
            ...current,
            questions: current.questions.map((question, index) =>
                index === questionIndex
                    ? { ...question, options: [...question.options, ''] }
                    : question
            )
        }));
    };

    const removeOption = (questionIndex, optionIndex) => {
        setForm(current => ({
            ...current,
            questions: current.questions.map((question, index) => {
                if (index !== questionIndex || question.options.length <= 2) return question;
                const options = question.options.filter((_, i) => i !== optionIndex);
                let correctOption = question.correctOption;
                if (correctOption === optionIndex) correctOption = 0;
                else if (correctOption > optionIndex) correctOption -= 1;
                return { ...question, options, correctOption };
            })
        }));
    };

    const addQuestion = () => {
        setForm(current => ({
            ...current,
            questions: [...current.questions, createQuestion(current.questions.length + 1)]
        }));
    };

    const removeQuestion = (index) => {
        setForm(current => ({
            ...current,
            questions: current.questions.length > 1
                ? current.questions
                    .filter((_, i) => i !== index)
                    .map((question, i) => ({ ...question, sortOrder: i + 1 }))
                : current.questions
        }));
    };


    const saveTest = async (event) => {
        event.preventDefault();
        setError('');
        setMessage('');

        if (!form.sectionId) {
            setError('Выберите раздел обучения.');
            return;
        }
        if (!form.title.trim()) {
            setError('Укажите название диагностики.');
            return;
        }
        if (form.beginnerMaxPercent < 0 || form.beginnerMaxPercent >= form.intermediateMaxPercent ||
            form.intermediateMaxPercent > 100) {
            setError('Проверьте пороги: начальный должен быть меньше среднего, значения — от 0 до 100.');
            return;
        }
        for (let i = 0; i < form.questions.length; i += 1) {
            const question = form.questions[i];
            if (!question.topic.trim() || !question.text.trim() ||
                question.options.length < 2 ||
                question.options.some(option => !option.trim()) ||
                question.correctOption < 0 ||
                question.correctOption >= question.options.length) {
                setError(`Проверьте вопрос №${i + 1}: заполните тему, формулировку, варианты и правильный ответ.`);
                return;
            }
        }

        const payload = {
            id: form.id,
            sectionId: Number(form.sectionId),
            title: form.title.trim(),
            active: Boolean(form.active),
            beginnerMaxPercent: Number(form.beginnerMaxPercent),
            intermediateMaxPercent: Number(form.intermediateMaxPercent),
            questions: form.questions.map((question, index) => ({
                ...question,
                topic: question.topic.trim(),
                text: question.text.trim(),
                options: question.options.map(option => option.trim()),
                correctOption: Number(question.correctOption),
                sortOrder: index + 1
            }))
        };

        setSaving(true);
        try {
            if (form.id) {
                await request(`${API_URL}/admin/diagnostics/${form.id}`, {
                    method: 'PUT',
                    body: JSON.stringify(payload)
                });
                setMessage('Изменения диагностики сохранены.');
            } else {
                await request(`${API_URL}/admin/diagnostics`, {
                    method: 'POST',
                    body: JSON.stringify(payload)
                });
                setMessage('Диагностика создана.');
            }
            setForm(null);
            await loadTests();
        } catch (err) {
            setError(`Не удалось сохранить диагностику: ${err.message}`);
        } finally {
            setSaving(false);
        }
    };

    const deleteTest = async (test) => {
        if (!window.confirm(`Удалить диагностику «${test.title}»? Это действие нельзя отменить.`)) return;
        setError('');
        setMessage('');
        try {
            await request(`${API_URL}/admin/diagnostics/${test.id}`, { method: 'DELETE' });
            setMessage('Диагностика удалена.');
            if (form?.id === test.id) setForm(null);
            await loadTests();
        } catch (err) {
            let message = err.message || 'Неизвестная ошибка';

            try {
                const parsed = JSON.parse(message);
                if (parsed.message) message = parsed.message;
                else if (parsed.detail) message = parsed.detail;
            } catch {
                // Оставляю исходное сообщение, если сервер вернул обычный текст.
            }

            if (/409|CONFLICT/i.test(message)) {
                message = 'По этой диагностике уже есть результаты. Отключите её вместо удаления.';
            }

            setError(message);
        }
    };

    return (
        <div className="admin-diagnostic">
            <div className="admin-diagnostic__top">
                <div>
                    <h2>Входная диагностика</h2>
                    <p>Создавайте тесты и настраивайте вопросы для определения уровня знаний ученика.</p>
                </div>
                {!form && (
                    <button className="ad-button ad-button--primary" onClick={startNew}>
                        + Создать диагностику
                    </button>
                )}
            </div>

            {message && <div className="ad-alert ad-alert--success">{message}</div>}
            {error && <div className="ad-alert ad-alert--error">{error}</div>}

            {form ? (
                <form className="ad-editor" onSubmit={saveTest}>
                    <div className="ad-editor__header">
                        <div>
                            <h3>{form.id ? 'Редактирование диагностики' : 'Новая диагностика'}</h3>
                            <p>Одна диагностика привязывается к одному разделу обучения.</p>
                        </div>
                        <button type="button" className="ad-button" onClick={() => setForm(null)}>
                            Закрыть
                        </button>
                    </div>

                    <div className="ad-grid ad-grid--test">
                        <label className="ad-field">
                            <span>Раздел обучения</span>
                            <select
                                value={form.sectionId}
                                disabled={Boolean(form.id)}
                                onChange={event => updateForm('sectionId', event.target.value)}
                                required
                            >
                                <option value="">Выберите раздел</option>
                                {sections.map(section => (
                                    <option key={section.id} value={section.id}>{section.name}</option>
                                ))}
                            </select>
                            {form.id && <small>Раздел существующей диагностики не меняется.</small>}
                        </label>

                        <label className="ad-field">
                            <span>Название диагностики</span>
                            <input
                                value={form.title}
                                onChange={event => updateForm('title', event.target.value)}
                                maxLength={200}
                                placeholder="Например, Входная диагностика — Английский язык"
                                required
                            />
                        </label>
                    </div>

                    <label className="ad-switch">
                        <input
                            type="checkbox"
                            checked={Boolean(form.active)}
                            onChange={event => updateForm('active', event.target.checked)}
                        />
                        <span>Диагностика активна и доступна ученикам</span>
                    </label>

                    <section className="ad-section">
                        <div className="ad-section__heading">
                            <div>
                                <h3>Пороги определения уровня</h3>
                                <p>Процент правильных ответов. Продвинутый уровень — выше среднего порога.</p>
                            </div>
                        </div>
                        <div className="ad-grid ad-grid--thresholds">
                            <label className="ad-field">
                                <span>До какого процента — начальный уровень</span>
                                <div className="ad-number">
                                    <input
                                        type="number"
                                        min="0"
                                        max="99"
                                        value={form.beginnerMaxPercent}
                                        onChange={event => updateForm('beginnerMaxPercent', Number(event.target.value))}
                                    />
                                    <span>%</span>
                                </div>
                            </label>
                            <label className="ad-field">
                                <span>До какого процента — средний уровень</span>
                                <div className="ad-number">
                                    <input
                                        type="number"
                                        min="1"
                                        max="100"
                                        value={form.intermediateMaxPercent}
                                        onChange={event => updateForm('intermediateMaxPercent', Number(event.target.value))}
                                    />
                                    <span>%</span>
                                </div>
                            </label>
                        </div>
                    </section>

                    <section className="ad-section">
                        <div className="ad-section__heading">
                            <div>
                                <h3>Вопросы теста</h3>
                                <p>Укажите тему, формулировку, варианты и правильный ответ для каждого вопроса.</p>
                            </div>
                            <span className="ad-count">{form.questions.length} шт.</span>
                        </div>

                        {form.questions.map((question, index) => (
                            <article className="ad-question" key={question.id}>
                                <div className="ad-question__header">
                                    <h4>Вопрос {index + 1}</h4>
                                    <div className="ad-question__actions">
                                        <label className="ad-switch ad-switch--small">
                                            <input
                                                type="checkbox"
                                                checked={question.active !== false}
                                                onChange={event => updateQuestion(index, 'active', event.target.checked)}
                                            />
                                            <span>Активен</span>
                                        </label>
                                        <button
                                            type="button"
                                            className="ad-button ad-button--danger-ghost"
                                            onClick={() => removeQuestion(index)}
                                            disabled={form.questions.length <= 1}
                                        >
                                            Удалить
                                        </button>
                                    </div>
                                </div>

                                <label className="ad-field">
                                    <span>Тема вопроса</span>
                                    <input
                                        value={question.topic}
                                        onChange={event => updateQuestion(index, 'topic', event.target.value)}
                                        placeholder="Например, Present Simple"
                                        required
                                    />
                                </label>

                                <label className="ad-field">
                                    <span>Текст вопроса</span>
                                    <textarea
                                        value={question.text}
                                        onChange={event => updateQuestion(index, 'text', event.target.value)}
                                        rows={3}
                                        placeholder="Введите формулировку вопроса"
                                        required
                                    />
                                </label>

                                <div className="ad-options">
                                    <div className="ad-options__heading">
                                        <strong>Варианты ответа</strong>
                                        <small>Отметьте правильный вариант</small>
                                    </div>
                                    {question.options.map((option, optionIndex) => (
                                        <div className="ad-option" key={`${question.id}-${optionIndex}`}>
                                            <label className="ad-radio">
                                                <input
                                                    type="radio"
                                                    name={`correct-${question.id}`}
                                                    checked={Number(question.correctOption) === optionIndex}
                                                    onChange={() => updateQuestion(index, 'correctOption', optionIndex)}
                                                />
                                                <span>{optionIndex + 1}</span>
                                            </label>
                                            <input
                                                value={option}
                                                onChange={event => updateOption(index, optionIndex, event.target.value)}
                                                placeholder={`Вариант ${optionIndex + 1}`}
                                                required
                                            />
                                            <button
                                                type="button"
                                                className="ad-icon-button"
                                                title="Удалить вариант"
                                                onClick={() => removeOption(index, optionIndex)}
                                                disabled={question.options.length <= 2}
                                            >
                                                ×
                                            </button>
                                        </div>
                                    ))}
                                    <button type="button" className="ad-text-button" onClick={() => addOption(index)}>
                                        + Добавить вариант ответа
                                    </button>
                                </div>
                            </article>
                        ))}

                        <button type="button" className="ad-button ad-button--secondary" onClick={addQuestion}>
                            + Добавить вопрос
                        </button>
                    </section>

                    

                    <div className="ad-editor__footer">
                        <button type="button" className="ad-button" onClick={() => setForm(null)}>
                            Отмена
                        </button>
                        <button type="submit" className="ad-button ad-button--primary" disabled={saving}>
                            {saving ? 'Сохранение…' : 'Сохранить диагностику'}
                        </button>
                    </div>
                </form>
            ) : (
                <div className="ad-test-list">
                    {loading ? (
                        <p className="ad-empty">Загружаю диагностики…</p>
                    ) : tests.length === 0 ? (
                        <div className="ad-empty">
                            <strong>Диагностик пока нет</strong>
                            <span>Создайте первую диагностику и добавьте вопросы.</span>
                        </div>
                    ) : tests.map(test => (
                        <article className="ad-test-card" key={test.id}>
                            <div className="ad-test-card__main">
                                <div className="ad-test-card__title">
                                    <h3>{test.title}</h3>
                                    <span className={test.active ? 'ad-status ad-status--active' : 'ad-status'}>
                                        {test.active ? 'Активна' : 'Выключена'}
                                    </span>
                                </div>
                                <p>{test.sectionName || sections.find(s => Number(s.id) === Number(test.sectionId))?.name || 'Раздел не указан'}</p>
                                <div className="ad-test-card__meta">
                                    <span>{test.questions?.length || 0} вопросов</span>
                                    <span>Начальный: до {test.beginnerMaxPercent ?? 40}%</span>
                                    <span>Средний: до {test.intermediateMaxPercent ?? 75}%</span>
                                </div>
                            </div>
                            <div className="ad-test-card__actions">
                                <button className="ad-button ad-button--secondary" onClick={() => editTest(test)}>
                                    Редактировать
                                </button>
                                <button className="ad-button ad-button--danger-ghost" onClick={() => deleteTest(test)}>
                                    Удалить
                                </button>
                            </div>
                        </article>
                    ))}
                </div>
            )}
        </div>
    );
}
