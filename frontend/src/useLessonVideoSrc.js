import { useCallback, useEffect, useRef, useState } from 'react';

// Обновляю ссылку на видео заранее, пока срок действия токена не истёк.
const REFRESH_INTERVAL_MS = 20 * 60 * 1000;

// Не запрашиваю новую ссылку после ошибки чаще, чем раз в несколько секунд.
const ERROR_RETRY_GAP_MS = 5000;

// Прекращаю повторные запросы, если видео не открывается подряд несколько раз (например, файл удалён).
const MAX_ERROR_RETRIES = 3;

// Получаю временную ссылку на видео урока и продлеваю её, не прерывая просмотр.
// Если ссылка всё же устарела (например, после долгой паузы), запрашиваю новую
// и продолжаю с того же места.
export default function useLessonVideoSrc({ lessonId, enabled, loadStreamUrl }) {
    const videoRef = useRef(null);
    const restoreRef = useRef(null);
    const lastRefreshRef = useRef(0);
    const errorRetriesRef = useRef(0);
    const latestLessonRef = useRef(lessonId);
    const loadRef = useRef(loadStreamUrl);
    const [state, setState] = useState({ lessonId: null, src: '' });

    useEffect(() => {
        loadRef.current = loadStreamUrl;
        latestLessonRef.current = lessonId;
    });

    // Запрашиваю новую ссылку и запоминаю место просмотра, если видео уже идёт.
    const refresh = useCallback(async keepPosition => {
        if (!lessonId) return;

        try {
            const url = await loadRef.current(lessonId);

            // Игнорирую ответ, если ученик уже открыл другой урок.
            if (!url || latestLessonRef.current !== lessonId) return;

            const video = videoRef.current;

            if (keepPosition && video) {
                restoreRef.current = {
                    time: video.currentTime,
                    play: !video.paused,
                };
            }

            lastRefreshRef.current = Date.now();
            setState({ lessonId, src: url });
        } catch {
            // Оставляю прежнюю ссылку: следующая попытка будет по таймеру или при ошибке плеера.
        }
    }, [lessonId]);

    useEffect(() => {
        if (!enabled || !lessonId) return undefined;

        refresh(false);
        const timer = setInterval(() => refresh(true), REFRESH_INTERVAL_MS);

        return () => clearInterval(timer);
    }, [enabled, lessonId, refresh]);

    // После смены ссылки возвращаю плеер на прежнее место.
    const handleLoadedMetadata = useCallback(() => {
        errorRetriesRef.current = 0;

        const restore = restoreRef.current;
        const video = videoRef.current;

        if (!restore || !video) return;

        restoreRef.current = null;
        video.currentTime = restore.time;

        if (restore.play) {
            video.play().catch(() => {});
        }
    }, []);

    // Если токен истёк и плеер получил отказ, запрашиваю новую ссылку.
    const handleError = useCallback(() => {
        if (Date.now() - lastRefreshRef.current < ERROR_RETRY_GAP_MS) return;
        if (errorRetriesRef.current >= MAX_ERROR_RETRIES) return;

        errorRetriesRef.current += 1;
        refresh(true);
    }, [refresh]);

    return {
        src: enabled && state.lessonId === lessonId ? state.src : '',
        videoRef,
        handleLoadedMetadata,
        handleError,
    };
}
