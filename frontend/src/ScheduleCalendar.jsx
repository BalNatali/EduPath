import { useMemo, useState } from 'react';

const WEEKDAYS = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];


function toDate(value) {
    if (!value) return null;

    const date = new Date(`${String(value).slice(0, 10)}T00:00:00`);

    return Number.isNaN(date.getTime()) ? null : date;
}

function dateKey(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');

    return `${year}-${month}-${day}`;
}

function startOfWeek(date) {
    const result = new Date(date);
    const day = (result.getDay() + 6) % 7;

    result.setDate(result.getDate() - day);
    result.setHours(0, 0, 0, 0);

    return result;
}

function addDays(date, amount) {
    const result = new Date(date);
    result.setDate(result.getDate() + amount);

    return result;
}

function formatTime(value) {
    return value ? String(value).slice(0, 5) : '';
}

export default function ScheduleCalendar({
                                             schedule = [],
                                             onStartLesson
                                         }) {
    const [view, setView] = useState('week');
    const [currentDate, setCurrentDate] = useState(() => new Date());

    const weekOptions = useMemo(() => {
        const anchor = startOfWeek(new Date());

        return Array.from({ length: 79 }, (_, index) => {
            const start = addDays(anchor, (index - 26) * 7);
            const end = addDays(start, 6);

            const startLabel = start.toLocaleDateString('ru-RU', {
                day: 'numeric',
                month: 'short'
            });
            const endLabel = end.toLocaleDateString('ru-RU', {
                day: 'numeric',
                month: 'short',
                year: 'numeric'
            });

            return {
                value: dateKey(start),
                label: `${startLabel} — ${endLabel}`
            };
        });
    }, []);

    const monthOptions = useMemo(() => {
        const anchor = new Date();
        anchor.setDate(1);

        return Array.from({ length: 61 }, (_, index) => {
            const month = new Date(
                anchor.getFullYear(),
                anchor.getMonth() + index - 24,
                1
            );

            return {
                value: `${month.getFullYear()}-${String(month.getMonth() + 1).padStart(2, '0')}`,
                label: month.toLocaleDateString('ru-RU', {
                    month: 'long',
                    year: 'numeric'
                })
            };
        });
    }, []);

    const today = new Date();
    today.setHours(0, 0, 0, 0);

    const events = useMemo(() => {
        return (Array.isArray(schedule) ? schedule : [])
            .map(item => {
                const isLesson = item.lessonId != null;

                return {
                    ...item,
                    calendarDate: item.scheduledDate || item.date,
                    calendarTitle: item.title || (
                        isLesson ? 'Учебный урок' : 'Дополнительное занятие'
                    ),
                    calendarSubtitle: item.reason || item.description || '',
                    calendarType: isLesson
                        ? (item.type === 'REVIEW' ? 'review' : 'lesson')
                        : 'event',
                    calendarStart: item.startTime,
                    calendarEnd: item.endTime,
                    calendarAction: isLesson ? 'lesson' : 'event'
                };
            })
            .filter(item => toDate(item.calendarDate))
            .sort((a, b) => {
                const dateDifference = String(a.calendarDate).localeCompare(
                    String(b.calendarDate)
                );

                if (dateDifference !== 0) return dateDifference;

                return formatTime(a.calendarStart).localeCompare(
                    formatTime(b.calendarStart)
                );
            });
    }, [schedule]);

    const eventsByDate = useMemo(() => {
        const grouped = {};

        events.forEach(item => {
            const key = String(item.calendarDate).slice(0, 10);

            if (!grouped[key]) grouped[key] = [];

            grouped[key].push(item);
        });

        return grouped;
    }, [events]);

    const visibleDays = useMemo(() => {
        if (view === 'week') {
            const firstDay = startOfWeek(currentDate);

            return Array.from({ length: 7 }, (_, index) =>
                addDays(firstDay, index)
            );
        }

        const firstDay = new Date(
            currentDate.getFullYear(),
            currentDate.getMonth(),
            1
        );

        const calendarStart = startOfWeek(firstDay);

        return Array.from({ length: 42 }, (_, index) =>
            addDays(calendarStart, index)
        );
    }, [currentDate, view]);

    const agendaDays = useMemo(() => {
        if (view === 'week') return visibleDays;

        return visibleDays.filter(day =>
            day.getMonth() === currentDate.getMonth()
            && day.getFullYear() === currentDate.getFullYear()
        );
    }, [visibleDays, view, currentDate]);

    const agendaDaysWithEvents = useMemo(
        () => agendaDays.filter(day =>
            (eventsByDate[dateKey(day)] || []).length > 0
        ),
        [agendaDays, eventsByDate]
    );

    const selectedPeriodValue = view === 'week'
        ? dateKey(startOfWeek(currentDate))
        : `${currentDate.getFullYear()}-${String(currentDate.getMonth() + 1).padStart(2, '0')}`;

    function handlePeriodChange(value) {
        if (view === 'week') {
            const selectedWeek = toDate(value);
            if (selectedWeek) setCurrentDate(selectedWeek);
            return;
        }

        const [year, month] = value.split('-').map(Number);
        if (year && month) {
            setCurrentDate(new Date(year, month - 1, 1));
        }
    }

    function renderEvent(item, index) {
        return (
            <div
                className={`schedule-calendar-event ${item.calendarType}`}
                key={`${item.calendarAction}-${item.id ?? index}-${index}`}
            >
                <div className="schedule-calendar-event-time">
                    {formatTime(item.calendarStart)}
                    {item.calendarEnd ? `–${formatTime(item.calendarEnd)}` : ''}
                </div>

                <strong>{item.calendarTitle}</strong>

                {item.calendarSubtitle && (
                    <span>{item.calendarSubtitle}</span>
                )}

                {item.calendarAction === 'lesson' && (
                    <button
                        type="button"
                        className="schedule-calendar-start"
                        onClick={() => onStartLesson?.(item)}
                    >
                        Начать →
                    </button>
                )}
            </div>
        );
    }

    return (
        <section className="schedule-planner">
            <style>{`
                .schedule-planner {
                    width: 100%;
                    color: var(--text-primary, #263449);
                }

                .schedule-planner-toolbar {
                    display: flex;
                    align-items: center;
                    justify-content: space-between;
                    gap: 16px;
                    flex-wrap: wrap;
                    margin-bottom: 20px;
                }

                .schedule-planner-navigation {
                    display: flex;
                    align-items: center;
                    gap: 10px;
                    flex-wrap: wrap;
                }

                .schedule-planner-navigation button,
                .schedule-planner-view button {
                    border: 1px solid var(--border-color, #e7eaf0);
                    background: var(--card-bg, #fff);
                    color: inherit;
                    border-radius: 11px;
                    padding: 9px 13px;
                    font-size: 14px;
                    cursor: pointer;
                }

                .schedule-planner-navigation button:hover,
                .schedule-planner-view button:hover {
                    border-color: #8b9cf5;
                }

                .schedule-planner-period {
                    font-size: 16px;
                    font-weight: 700;
                    text-transform: capitalize;
                    min-width: 190px;
                    text-align: center;
                }
                .schedule-planner-date {
                    width: 190px;
                    min-width: 0;
                    min-height: 42px;
                    padding: 8px 11px;
                    border: 1px solid var(--border-color, #e7eaf0);
                    border-radius: 11px;
                    background: var(--card-bg, #fff);
                    color: inherit;
                    font: inherit;
                    font-size: 14px;
                    cursor: pointer;
                }
                .schedule-planner-date:focus-visible,
                .schedule-calendar-day-number:focus-visible {
                    outline: 2px solid #6677e6;
                    outline-offset: 3px;
                }

                .schedule-planner-period-picker {
                    display: flex;
                    align-items: center;
                    gap: 10px;
                    min-width: 260px;
                }

                .schedule-planner-period-picker label {
                    color: var(--text-secondary, #8791a3);
                    font-size: 13px;
                    font-weight: 600;
                    white-space: nowrap;
                }

                .schedule-planner-period-select {
                    width: 100%;
                    min-width: 190px;
                    min-height: 42px;
                    padding: 8px 34px 8px 12px;
                    border: 1px solid var(--border-color, #e7eaf0);
                    border-radius: 11px;
                    background: var(--card-bg, #fff);
                    color: inherit;
                    font: inherit;
                    font-size: 14px;
                    cursor: pointer;
                }

                .schedule-planner-view {
                    display: flex;
                    gap: 6px;
                    padding: 4px;
                    background: var(--soft-bg, #f4f6fa);
                    border-radius: 13px;
                }

                .schedule-planner-view button {
                    border: none;
                    background: transparent;
                }

                .schedule-planner-view button.active {
                    background: var(--card-bg, #fff);
                    color: #5367d9;
                    font-weight: 700;
                    box-shadow: 0 2px 8px rgba(30, 45, 80, .08);
                }

                .schedule-calendar {
                    overflow: hidden;
                    border: 1px solid var(--border-color, #e8ebf1);
                    border-radius: 17px;
                    background: var(--card-bg, #fff);
                }

                .schedule-calendar-weekdays,
                .schedule-calendar-grid {
                    display: grid;
                    grid-template-columns: repeat(7, minmax(0, 1fr));
                }

                .schedule-calendar-weekday {
                    padding: 13px 6px;
                    text-align: center;
                    color: var(--text-secondary, #8791a3);
                    font-size: 12px;
                    font-weight: 700;
                    border-bottom: 1px solid var(--border-color, #e8ebf1);
                }

                .schedule-calendar-day {
                    min-width: 0;
                    min-height: 155px;
                    padding: 9px;
                    border-right: 1px solid var(--border-color, #edf0f4);
                    border-bottom: 1px solid var(--border-color, #edf0f4);
                    background: var(--card-bg, #fff);
                }

                .schedule-calendar-day:nth-child(7n) {
                    border-right: none;
                }

                .schedule-calendar-day.outside {
                    background: var(--soft-bg, #f8f9fc);
                    opacity: .55;
                }

                .schedule-calendar-day.today {
                    background: rgba(102, 119, 230, .055);
                }

                .schedule-calendar-day-number {
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    width: 34px;
                    height: 34px;
                    margin: 0 0 8px;
                    padding: 0;
                    border: 0;
                    border-radius: 50%;
                    background: transparent;
                    color: inherit;
                    font: inherit;
                    font-size: 13px;
                    font-weight: 700;
                    cursor: pointer;
                    transition: background .15s ease, color .15s ease;
                }
                .schedule-calendar-day-number:hover {
                    background: #eef0ff;
                    color: #5367d9;
                }
                .schedule-calendar-day.selected .schedule-calendar-day-number {
                    background: #5367d9;
                    color: #fff;
                }
                .schedule-calendar-day.today:not(.selected) .schedule-calendar-day-number {
                    box-shadow: inset 0 0 0 1px #6677e6;
                    color: #5367d9;
                }

                .schedule-calendar-day.today .schedule-calendar-day-number {
                    background: #6677e6;
                    color: #fff;
                }

                .schedule-calendar-events {
                    display: flex;
                    flex-direction: column;
                    gap: 6px;
                }

                .schedule-calendar-event {
                    display: flex;
                    flex-direction: column;
                    gap: 4px;
                    padding: 8px;
                    border-radius: 9px;
                    border-left: 3px solid #6677e6;
                    background: #eef0ff;
                    color: #35416f;
                    font-size: 12px;
                    overflow-wrap: anywhere;
                }

                .schedule-calendar-event.review {
                    border-left-color: #e5a344;
                    background: #fff5e7;
                    color: #805b27;
                }

                .schedule-calendar-event.event {
                    border-left-color: #39a98b;
                    background: #e9f7f2;
                    color: #286b59;
                }

                .schedule-calendar-event strong {
                    font-size: 12px;
                    line-height: 1.35;
                }

                .schedule-calendar-event span {
                    opacity: .8;
                    line-height: 1.3;
                }

                .schedule-calendar-event-time {
                    font-size: 11px;
                    font-weight: 700;
                    opacity: .8;
                }

                .schedule-calendar-start {
                    align-self: flex-start;
                    border: none;
                    background: transparent;
                    padding: 3px 0 0;
                    color: inherit;
                    font-weight: 700;
                    font-size: 11px;
                    cursor: pointer;
                }

                .schedule-calendar-start:hover {
                    text-decoration: underline;
                }

                .schedule-calendar-empty {
                    padding: 30px 15px;
                    text-align: center;
                    color: var(--text-secondary, #8791a3);
                    font-size: 14px;
                }

                .schedule-calendar-agenda {
                    display: none;
                }

                .schedule-planner-legend {
                    display: flex;
                    gap: 18px;
                    flex-wrap: wrap;
                    margin-top: 15px;
                    color: var(--text-secondary, #7d8798);
                    font-size: 12px;
                }

                .schedule-planner-legend span {
                    display: inline-flex;
                    align-items: center;
                    gap: 7px;
                }

                .schedule-planner-legend i {
                    width: 9px;
                    height: 9px;
                    border-radius: 3px;
                    background: #6677e6;
                }

                .schedule-planner-legend .review-dot {
                    background: #e5a344;
                }

                .schedule-planner-legend .event-dot {
                    background: #39a98b;
                }

                @media (max-width: 820px) {
                    .schedule-planner-toolbar {
                        align-items: stretch;
                        gap: 12px;
                        margin-bottom: 14px;
                    }

                    .schedule-planner-view {
                        width: 100%;
                    }

                    .schedule-planner-view button {
                        flex: 1;
                        min-height: 42px;
                    }

                    .schedule-planner-period-picker {
                        display: flex;
                        flex-direction: column;
                        align-items: stretch;
                        width: 100%;
                        min-width: 0;
                        gap: 6px;
                    }

                    .schedule-planner-period-select {
                        width: 100%;
                        min-width: 0;
                        min-height: 44px;
                    }

                    .schedule-calendar-weekdays,
                    .schedule-calendar-grid {
                        display: none;
                    }

                    .schedule-calendar {
                        overflow: visible;
                        border: 0;
                        background: transparent;
                    }

                    .schedule-calendar-empty {
                        display: none;
                    }

                    .schedule-calendar-agenda {
                        display: flex;
                        flex-direction: column;
                        gap: 12px;
                    }

                    .schedule-calendar-agenda-day {
                        padding: 14px;
                        border: 1px solid var(--border-color, #e8ebf1);
                        border-radius: 14px;
                        background: var(--card-bg, #fff);
                    }

                    .schedule-calendar-agenda-day.today {
                        border-color: #9aa7f2;
                        box-shadow: 0 0 0 2px rgba(102, 119, 230, .08);
                    }

                    .schedule-calendar-agenda-heading {
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                        gap: 10px;
                        margin-bottom: 11px;
                        color: var(--text-primary, #263449);
                        font-size: 14px;
                        text-transform: capitalize;
                    }

                    .schedule-calendar-agenda-heading > span {
                        flex: 0 0 auto;
                        padding: 4px 8px;
                        border-radius: 20px;
                        background: #eef0ff;
                        color: #5367d9;
                        font-size: 11px;
                        font-weight: 700;
                        text-transform: none;
                    }

                    .schedule-calendar-agenda-events {
                        display: flex;
                        flex-direction: column;
                        gap: 9px;
                    }

                    .schedule-calendar-agenda .schedule-calendar-event {
                        gap: 6px;
                        padding: 12px;
                        border-radius: 11px;
                        font-size: 13px;
                    }

                    .schedule-calendar-agenda .schedule-calendar-event-time {
                        font-size: 13px;
                    }

                    .schedule-calendar-agenda .schedule-calendar-event strong {
                        font-size: 14px;
                        line-height: 1.4;
                    }

                    .schedule-calendar-agenda .schedule-calendar-event span {
                        font-size: 13px;
                        line-height: 1.45;
                    }

                    .schedule-calendar-agenda .schedule-calendar-start {
                        min-height: 40px;
                        padding: 7px 0 0;
                        font-size: 13px;
                    }

                    .schedule-calendar-agenda-empty {
                        padding: 24px 16px;
                        border: 1px dashed var(--border-color, #dce1eb);
                        border-radius: 14px;
                        background: var(--card-bg, #fff);
                        color: var(--text-secondary, #8791a3);
                        font-size: 14px;
                        text-align: center;
                    }

                    .schedule-planner-legend {
                        gap: 10px 15px;
                        margin-top: 13px;
                        font-size: 12px;
                    }
                }

                @media (max-width: 700px) {
                    .schedule-planner-toolbar {
                        align-items: flex-start;
                    }

                    .schedule-planner-period {
                        min-width: 0;
                        font-size: 14px;
                    }

                    .schedule-calendar-day {
                        min-height: 100px;
                        padding: 5px;
                    }

                    .schedule-calendar-event {
                        padding: 5px;
                        font-size: 10px;
                    }

                    .schedule-calendar-event strong {
                        font-size: 10px;
                    }

                    .schedule-calendar-weekday {
                        font-size: 10px;
                        padding: 9px 2px;
                    }
                }
            `}</style>

            <div className="schedule-planner-toolbar">
                <div className="schedule-planner-view">
                    <button
                        type="button"
                        className={view === 'week' ? 'active' : ''}
                        onClick={() => setView('week')}
                    >
                        Неделя
                    </button>

                    <button
                        type="button"
                        className={view === 'month' ? 'active' : ''}
                        onClick={() => setView('month')}
                    >
                        Месяц
                    </button>
                </div>

                <div className="schedule-planner-period-picker">
                    <label htmlFor="schedule-period-select">
                        {view === 'week' ? 'Выберите неделю' : 'Выберите месяц'}
                    </label>

                    <select
                        id="schedule-period-select"
                        className="schedule-planner-period-select"
                        value={selectedPeriodValue}
                        onChange={event => handlePeriodChange(event.target.value)}
                    >
                        {(view === 'week' ? weekOptions : monthOptions).map(option => (
                            <option key={option.value} value={option.value}>
                                {option.label}
                            </option>
                        ))}
                    </select>
                </div>
            </div>

            <div className="schedule-calendar">
                <div className="schedule-calendar-weekdays">
                    {WEEKDAYS.map(day => (
                        <div className="schedule-calendar-weekday" key={day}>
                            {day}
                        </div>
                    ))}
                </div>

                <div className="schedule-calendar-grid">
                    {visibleDays.map(day => {
                        const key = dateKey(day);
                        const dayEvents = eventsByDate[key] || [];
                        const isToday = day.getTime() === today.getTime();
                        const isOutsideMonth =
                            day.getMonth() !== currentDate.getMonth();

                        return (
                            <div
                                key={key}
                                className={[
                                    'schedule-calendar-day',
                                    isToday ? 'today' : '',
                                    dateKey(day) === dateKey(currentDate) ? 'selected' : '',
                                    view === 'month' && isOutsideMonth ? 'outside' : ''
                                ].filter(Boolean).join(' ')}
                            >
                                <button
                                    type="button"
                                    className="schedule-calendar-day-number"
                                    aria-label={`Выбрать ${day.toLocaleDateString('ru-RU', {
                                        day: 'numeric',
                                        month: 'long',
                                        year: 'numeric'
                                    })}`}
                                    aria-pressed={dateKey(day) === dateKey(currentDate)}
                                    onClick={() => setCurrentDate(day)}
                                >
                                    {day.getDate()}
                                </button>

                                <div className="schedule-calendar-events">
                                    {dayEvents.map((item, index) =>
                                        renderEvent(item, index)
                                    )}
                                </div>
                            </div>
                        );
                    })}
                </div>

                {!events.length && (
                    <div className="schedule-calendar-empty">
                        Пока нет запланированных занятий.
                    </div>
                )}
            </div>

            <div className="schedule-calendar-agenda">
                {agendaDaysWithEvents.length > 0 ? (
                    agendaDaysWithEvents.map(day => {
                        const key = dateKey(day);
                        const dayEvents = eventsByDate[key] || [];
                        const isToday = dateKey(new Date()) === key;

                        return (
                            <section
                                key={key}
                                className={`schedule-calendar-agenda-day ${isToday ? 'today' : ''}`}
                            >
                                <div className="schedule-calendar-agenda-heading">
                                    <strong>
                                        {day.toLocaleDateString('ru-RU', {
                                            weekday: 'long',
                                            day: 'numeric',
                                            month: 'long'
                                        })}
                                    </strong>
                                    {isToday && <span>Сегодня</span>}
                                </div>

                                <div className="schedule-calendar-agenda-events">
                                    {dayEvents.map((item, index) => renderEvent(item, index))}
                                </div>
                            </section>
                        );
                    })
                ) : (
                    <div className="schedule-calendar-agenda-empty">
                        В выбранном периоде занятий нет.
                    </div>
                )}
            </div>

            <div className="schedule-planner-legend">
                <span><i /> Учебный урок</span>
                <span><i className="review-dot" /> Повторение</span>
                <span><i className="event-dot" /> Дополнительное занятие</span>
            </div>
        </section>
    );
}