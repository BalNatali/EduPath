
import { useCallback, useEffect, useRef, useState } from 'react';
import {
    Link,
    useLocation,
    useNavigate,
    useParams,
} from 'react-router-dom';
import './PublicSite.css';
import { API_URL, SERVER_URL } from './config.js';

/* ========================================
   ДАННЫЕ
   ======================================== */



function resolvePublicImage(imageUrl, fallback) {
    if (!imageUrl) return fallback;
    if (/^https?:\/\//i.test(imageUrl)) return imageUrl;

    return `${SERVER_URL}${
        imageUrl.startsWith('/') ? '' : '/'
    }${imageUrl}`;
}

function getSectionImage(section) {
    const name = (section?.name || '').toLowerCase();

    if (name.includes('программ')) {
        return resolvePublicImage(
            section?.imageUrl,
            '/images/programming.jpeg'
        );
    }

    if (name.includes('язык') || name.includes('иностран')) {
        return resolvePublicImage(
            section?.imageUrl,
            '/images/foreign_languages.jpeg'
        );
    }

    return resolvePublicImage(section?.imageUrl, '/images/corgi.png');
}

const COURSE_PRESENTATION = {
    "1": {
        description: "Английский для детей: знакомство с языком через новые слова, простые фразы, понятные темы и практические задания.",
        contentTitle: "Открывай английский с интересом",
        contentDescription: "Знакомься с английским языком постепенно, пополняй словарный запас и учись использовать новые слова и фразы.",
        features: [
            "Знакомство с английскими словами и выражениями",
            "Понимание простых фраз и вопросов",
            "Практика использования языка в повседневных ситуациях",
            "Постепенное расширение словарного запаса"
        ]
    },
    "2": {
        description: "Курс Scratch помогает детям познакомиться с программированием через создание собственных игр, анимаций и интерактивных историй.",
        contentTitle: "Создавай собственные игры",
        contentDescription: "Осваивай основы алгоритмического мышления и сразу применяй их в творческих проектах.",
        features: [
            "Знакомство с визуальной средой Scratch",
            "Создание персонажей и анимаций",
            "Разработка собственных игр",
            "Изучение последовательности команд и логики программ"
        ]
    },
    "80": {
        description: "На курсе Roblox ученики учатся создавать собственные игры в Roblox Studio, проектировать трёхмерные миры и знакомятся с основами программирования.",
        contentTitle: "Превращай идеи в игровые миры",
        contentDescription: "Изучай инструменты Roblox Studio и создавай собственные игровые проекты.",
        features: [
            "Знакомство с Roblox Studio",
            "Проектирование трёхмерных игровых миров",
            "Создание игровых механик",
            "Знакомство с основами программирования",
            "Разработка собственных игровых проектов"
        ]
    },
    "81": {
        description: "Курс Python знакомит с текстовым программированием. Ученики изучают основные конструкции языка, решают логические задачи и пишут первые программы.",
        contentTitle: "Напиши свою первую программу",
        contentDescription: "Переходи от простых алгоритмов к самостоятельному написанию программ на Python.",
        features: [
            "Знакомство с языком Python",
            "Переменные и типы данных",
            "Условия и циклы",
            "Алгоритмы и логические задачи",
            "Создание первых программ"
        ]
    }
};

function normalizePublicCourse(course) {
    const section = course.section || {};
    const sectionName = section.name || "Обучение";
    const presentation = COURSE_PRESENTATION[String(course.id)] || {};

    return {
        ...course,
        id: String(course.id),
        sectionId: section.id,
        title: course.title || "Курс",
        description: presentation.description || course.description || "Подробнее о программе обучения.",
        details: presentation.description || course.description || "Подробнее о программе обучения.",
        category: sectionName.toUpperCase(),
        categoryId: section.id != null ? String(section.id) : "",
        image: resolvePublicImage(
            course.imageUrl,
            getSectionImage(section)
        ),
        color: sectionName.toLowerCase().includes("программ")
            ? "blue"
            : "peach",
        contentTitle: presentation.contentTitle || "Учись через практику",
        contentDescription: presentation.contentDescription || "Знакомься с новыми знаниями и применяй их на практике.",
        features: presentation.features || [
            course.description || "Последовательное освоение материала",
            "Практические задания",
            "Применение полученных знаний"
        ]
    };
}

function usePublicCatalog() {
    const [courses, setCourses] = useState([]);
    const [sections, setSections] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(false);

    useEffect(() => {
        const controller = new AbortController();

        async function loadCatalog() {
            try {
                setLoading(true);
                setError(false);

                const [coursesResponse, sectionsResponse] = await Promise.all([
                    fetch(`${API_URL}/courses`, {
                        signal: controller.signal,
                    }),
                    fetch(`${API_URL}/course-sections`, {
                        signal: controller.signal,
                    }),
                ]);

                if (!coursesResponse.ok || !sectionsResponse.ok) {
                    throw new Error('Не удалось загрузить каталог.');
                }

                const [coursesData, sectionsData] = await Promise.all([
                    coursesResponse.json(),
                    sectionsResponse.json(),
                ]);

                setCourses(
                    Array.isArray(coursesData)
                        ? coursesData
                            .filter((course) =>
                                course &&
                                course.section &&
                                !/курс для обновления/i.test(course.title || "")
                            )
                            .map(normalizePublicCourse)
                        : []
                );

                setSections(
                    Array.isArray(sectionsData)
                        ? sectionsData
                        : []
                );
            } catch (loadError) {
                if (loadError.name !== 'AbortError') {
                    console.error('Ошибка загрузки публичного каталога:', loadError);
                    setError(true);
                }
            } finally {
                if (!controller.signal.aborted) {
                    setLoading(false);
                }
            }
        }

        loadCatalog();

        return () => controller.abort();
    }, []);

    return { courses, sections, loading, error };
}

/* ========================================
   ХЕЛПЕРЫ
   ======================================== */

function scrollToSection(id) {
    const element = document.getElementById(id);
    if (!element) return;

    const headerHeight = document.querySelector('.site-header')
        ?.getBoundingClientRect().height || 0;
    const targetTop = element.getBoundingClientRect().top
        + window.scrollY
        - headerHeight
        - 12;

    window.scrollTo({
        top: Math.max(0, targetTop),
        behavior: 'smooth',
    });
}

/** Перевожу пользователя в отдельные разделы или к нужному якорю главной. */
function useGoToSection() {
    const navigate = useNavigate();

    return useCallback(
        (id) => {
            if (id === 'about') {
                navigate('/about');
                return;
            }

            if (id === 'contact') {
                if (window.location.pathname === '/contacts'
                        && document.getElementById('contact')) {
                    scrollToSection('contact');
                } else {
                    navigate('/contacts#contact');
                }
                return;
            }

            navigate(`/#${id}`);
        },
        [navigate]
    );
}

/* ========================================
   ОБЩИЕ КОМПОНЕНТЫ
   ======================================== */

function Brand() {
    return (
        <Link to="/" className="brand" aria-label="Путь знаний — главная">
            <span className="brand-mark" aria-hidden="true">
                <span>П</span>
            </span>

            <span className="brand-copy">
                <span className="brand-name">Путь знаний</span>
                <span className="brand-subtitle">
                    Образовательная платформа
                </span>
            </span>
        </Link>
    );
}

function Header() {
    const [menuOpen, setMenuOpen] = useState(false);
    const location = useLocation();
    const goToSection = useGoToSection();

    useEffect(() => {
        let active = true;

        Promise.resolve().then(() => {
            if (active) setMenuOpen(false);
        });

        return () => {
            active = false;
        };
    }, [location.pathname, location.hash]);

    function closeMenu() {
        setMenuOpen(false);
    }

    function handleSectionClick(id) {
        closeMenu();
        goToSection(id);
    }

    return (
        <header className="site-header">
            <div className="header-inner">
                <Brand />

                <button
                    className="menu-toggle"
                    type="button"
                    aria-label={menuOpen ? 'Закрыть меню' : 'Открыть меню'}
                    aria-expanded={menuOpen}
                    onClick={() => setMenuOpen((open) => !open)}
                >
                    <span />
                    <span />
                    <span />
                </button>

                <nav
                    className={`main-nav ${menuOpen ? 'main-nav-open' : ''}`}
                    aria-label="Главная навигация"
                >
                    <Link
                        to="/"
                        className={
                            location.pathname === '/'
                                ? 'nav-link active'
                                : 'nav-link'
                        }
                        onClick={closeMenu}
                    >
                        Главная
                    </Link>

                    <Link
                        to="/courses"
                        className={
                            location.pathname.startsWith('/courses')
                                ? 'nav-link active'
                                : 'nav-link'
                        }
                        onClick={closeMenu}
                    >
                        Курсы
                    </Link>

                    <Link
                        to="/about"
                        className={location.pathname === '/about' ? 'nav-link active' : 'nav-link'}
                        onClick={closeMenu}
                    >
                        О нас
                    </Link>

                    <button
                        type="button"
                        className="button button-callback header-mobile-cta"
                        onClick={() => handleSectionClick('contact')}
                    >
                        <span aria-hidden="true">☎</span>
                        Заказать звонок
                    </button>

                    <Link
                        to="/app"
                        className="button button-account header-mobile-account"
                        onClick={closeMenu}
                    >
                        <span className="account-icon" aria-hidden="true">
                            ↗
                        </span>
                        Личный кабинет
                    </Link>
                </nav>

                <div className="header-actions">
                    <button
                        type="button"
                        className="button button-callback header-cta"
                        onClick={() => goToSection('contact')}
                    >
                        <span className="callback-icon" aria-hidden="true">
                            ☎
                        </span>
                        Заказать звонок
                    </button>

                    <Link to="/app" className="button button-account">
                        <span className="account-icon" aria-hidden="true">
                            ↗
                        </span>
                        Личный кабинет
                    </Link>
                </div>
            </div>
        </header>
    );
}

function Footer() {
    return (
        <footer className="site-footer">
            <div className="footer-inner">
                <div className="footer-brand-block">
                    <Brand />
                    <p className="footer-copy">
                        Помогаем учиться, пробовать новое и идти к своим целям.
                    </p>
                </div>

                <nav className="footer-nav" aria-label="Навигация в подвале">
                    <Link to="/">Главная</Link>
                    <Link to="/courses">Все курсы</Link>
                    <Link to="/about">О нас</Link>
                    <Link to="/contacts">Контакты</Link>
                    <Link to="/app">Личный кабинет</Link>
                </nav>

                <span className="footer-year">
                    © {new Date().getFullYear()} Путь знаний
                </span>
            </div>
        </footer>
    );
}

function TelegramButton() {
    // Вставьте сюда ссылку на Telegram — кнопка появится автоматически.
    const telegramUrl = '';

    if (!telegramUrl) {
        return null;
    }

    return (
        <a
            className="telegram-button"
            href={telegramUrl}
            target="_blank"
            rel="noopener noreferrer"
            aria-label="Написать нам в Telegram"
            title="Написать нам в Telegram"
        >
            <svg viewBox="0 0 24 24" aria-hidden="true">
                <path
                    d="M21.5 3.4 18.3 20c-.2 1.2-.9 1.5-1.8.9l-5-3.7-2.4 2.3c-.3.3-.5.5-1 .5l.4-5.1 9.3-8.4c.4-.4-.1-.6-.6-.2L5.7 13.5.8 12c-1.1-.3-1.1-1 .2-1.5L20.1 3c.9-.3 1.7.2 1.4 1.4Z"
                    fill="currentColor"
                />
            </svg>
        </a>
    );
}

function SectionHeading({ eyebrow, title, description }) {
    return (
        <div className="section-heading">
            <span className="eyebrow">{eyebrow}</span>
            <h2>{title}</h2>
            {description && <p>{description}</p>}
        </div>
    );
}

/**
 * Единая карточка: используется и для курсов (главная и каталог),
 * и для блока «Направления».
 */
function TileCard({ to, image, tag, title, text, price, buttonLabel }) {
    return (
        <article className="tile-card">
            {/* Ссылка-картинка дублирует кнопку ниже, поэтому скрыта от
                клавиатуры и скринридеров, чтобы не было лишних tab-стопов. */}
            <Link
                to={to}
                className="tile-card-image-link"
                tabIndex={-1}
                aria-hidden="true"
            >
                <img
                    className="tile-card-image"
                    src={image}
                    alt=""
                    loading="lazy"
                />
            </Link>

            <div className="tile-card-copy">
                <span className="tile-card-tag">{tag}</span>
                <h3>{title}</h3>
                <p>{text}</p>
                {price && <div className="tile-card-price">{price}</div>}
            </div>

            <Link to={to} className="tile-card-button">
                {buttonLabel} <span aria-hidden="true">→</span>
            </Link>
        </article>
    );
}

function formatMonthlyPrice(price) {
    if (price == null || price === "") return null;

    const amount = Number(price);
    if (!Number.isFinite(amount) || amount < 0) return null;

    return `${new Intl.NumberFormat("ru-RU", {
        maximumFractionDigits: 0
    }).format(amount)} ₽ за месяц`;
}

function CourseCard({ course }) {
    return (
        <TileCard
            to={`/courses/${course.id}`}
            image={course.image}
            tag={course.category}
            title={course.title}
            text={course.description}
            price={formatMonthlyPrice(course.price)}
            buttonLabel="Подробнее"
        />
    );
}

/**
 * Карусель направлений с бесконечным циклом, автопрокруткой и поддержкой свайпа.
 * Дублирую крайние карточки, чтобы переход с последней на первую был незаметным.
 */
function DirectionsCarousel({ sections }) {
    const viewportRef = useRef(null);
    const stepRef = useRef(0);
    const adjustingRef = useRef(false);
    const interactionTimerRef = useRef(null);
    const [visibleCount, setVisibleCount] = useState(2);
    const [paused, setPaused] = useState(false);
    const [activeIndex, setActiveIndex] = useState(0);

    useEffect(() => {
        const updateVisibleCount = () => {
            setVisibleCount(window.matchMedia('(max-width: 760px)').matches ? 1 : 2);
        };

        updateVisibleCount();
        window.addEventListener('resize', updateVisibleCount);
        return () => window.removeEventListener('resize', updateVisibleCount);
    }, []);

    const measureStep = useCallback(() => {
        const viewport = viewportRef.current;
        const firstCard = viewport?.querySelector('.directions-carousel-item');
        if (!viewport || !firstCard) return 0;

        const styles = window.getComputedStyle(viewport);
        const gap = Number.parseFloat(styles.columnGap || styles.gap) || 24;
        stepRef.current = firstCard.getBoundingClientRect().width + gap;
        return stepRef.current;
    }, []);

    const scrollToOriginalStart = useCallback(() => {
        const viewport = viewportRef.current;
        const step = measureStep();
        if (!viewport || !step) return;

        adjustingRef.current = true;
        viewport.scrollLeft = step * visibleCount;
        window.requestAnimationFrame(() => {
            adjustingRef.current = false;
        });
    }, [measureStep, visibleCount]);

    useEffect(() => {
        const frame = window.requestAnimationFrame(scrollToOriginalStart);
        return () => window.cancelAnimationFrame(frame);
    }, [sections.length, visibleCount, scrollToOriginalStart]);

    const moveNext = useCallback(() => {
        const viewport = viewportRef.current;
        const step = measureStep();
        if (!viewport || !step || sections.length < 2) return;
        viewport.scrollBy({ left: step, behavior: 'smooth' });
    }, [measureStep, sections.length]);

    const moveTo = useCallback((index) => {
        const viewport = viewportRef.current;
        const step = measureStep();
        if (!viewport || !step) return;
        viewport.scrollTo({
            left: step * (visibleCount + index),
            behavior: 'smooth',
        });
    }, [measureStep, visibleCount]);

    function handleScroll() {
        const viewport = viewportRef.current;
        const step = stepRef.current;
        if (!viewport || !step || adjustingRef.current || sections.length < 2) return;

        const currentIndex = Math.round(viewport.scrollLeft / step) - visibleCount;
        const normalizedIndex = ((currentIndex % sections.length) + sections.length) % sections.length;
        setActiveIndex(normalizedIndex);

    }

    const normalizeCarouselPosition = useCallback(() => {
        const viewport = viewportRef.current;
        const step = stepRef.current;
        if (!viewport || !step || adjustingRef.current || sections.length < 2) return;

        const firstOriginal = step * visibleCount;
        const firstAfterOriginals = step * (visibleCount + sections.length);
        if (viewport.scrollLeft < firstOriginal - step * 0.5) {
            adjustingRef.current = true;
            viewport.scrollLeft = step * (visibleCount + sections.length - 1);
        } else if (viewport.scrollLeft >= firstAfterOriginals - step * 0.5) {
            adjustingRef.current = true;
            viewport.scrollLeft = firstOriginal;
        }
        window.requestAnimationFrame(() => { adjustingRef.current = false; });
    }, [sections.length, visibleCount]);

    useEffect(() => {
        const viewport = viewportRef.current;
        if (!viewport) return undefined;
        viewport.addEventListener('scrollend', normalizeCarouselPosition);
        return () => viewport.removeEventListener('scrollend', normalizeCarouselPosition);
    }, [normalizeCarouselPosition]);

    function pauseAfterTouch() {
        setPaused(true);
        if (interactionTimerRef.current) window.clearTimeout(interactionTimerRef.current);
        interactionTimerRef.current = window.setTimeout(() => setPaused(false), 7000);
    }

    useEffect(() => () => {
        if (interactionTimerRef.current) window.clearTimeout(interactionTimerRef.current);
    }, []);

    useEffect(() => {
        if (paused || sections.length < 2) return undefined;
        const timer = window.setInterval(moveNext, 5200);
        return () => window.clearInterval(timer);
    }, [paused, sections.length, moveNext]);

    const before = sections.slice(-visibleCount).map((section, index) => ({
        section,
        key: `before-${section.id}-${index}`,
    }));
    const originals = sections.map(section => ({
        section,
        key: `original-${section.id}`,
    }));
    const after = sections.slice(0, visibleCount).map((section, index) => ({
        section,
        key: `after-${section.id}-${index}`,
    }));
    const items = sections.length > 1 ? [...before, ...originals, ...after] : originals;

    if (!sections.length) {
        return <p className="catalog-empty-state">Направления скоро появятся.</p>;
    }

    return (
        <div
            className="directions-carousel-shell"
            onMouseEnter={() => setPaused(true)}
            onMouseLeave={() => setPaused(false)}
            onFocusCapture={() => setPaused(true)}
            onBlurCapture={() => setPaused(false)}
            onTouchStart={pauseAfterTouch}
        >
            <button
                type="button"
                className="directions-carousel-arrow directions-carousel-arrow-prev"
                aria-label="Предыдущее направление"
                onClick={() => {
                    const viewport = viewportRef.current;
                    const step = measureStep();
                    if (viewport && step) viewport.scrollBy({ left: -step, behavior: 'smooth' });
                }}
                disabled={sections.length < 2}
            >
                <span aria-hidden="true">‹</span>
            </button>

            <div
                className="section-carousel"
                ref={viewportRef}
                onScroll={handleScroll}
                aria-label="Карусель направлений обучения"
                tabIndex={0}
            >
                {items.map(({ section, key }) => (
                    <div className="directions-carousel-item" key={key}>
                        <TileCard
                            to={`/courses?category=${section.id}`}
                            image={getSectionImage(section)}
                            tag="НАПРАВЛЕНИЕ ОБУЧЕНИЯ"
                            title={section.name}
                            text={section.description || 'Выбирай курс и открывай для себя новые знания.'}
                            buttonLabel="Смотреть курсы"
                        />
                    </div>
                ))}
            </div>

            <button
                type="button"
                className="directions-carousel-arrow directions-carousel-arrow-next"
                aria-label="Следующее направление"
                onClick={moveNext}
                disabled={sections.length < 2}
            >
                <span aria-hidden="true">›</span>
            </button>

            <div className="directions-carousel-footer">
                <span className="directions-carousel-hint">
                    <span aria-hidden="true">↔</span>
                    Листай карточки свайпом или стрелками
                </span>
                {sections.length > 1 && (
                    <div className="directions-carousel-dots" aria-label="Выбор направления">
                        {sections.map((section, index) => (
                            <button
                                key={section.id}
                                type="button"
                                className={index === activeIndex ? 'active' : ''}
                                aria-label={`Показать направление: ${section.name}`}
                                aria-current={index === activeIndex ? 'true' : undefined}
                                onClick={() => moveTo(index)}
                            />
                        ))}
                    </div>
                )}
            </div>
        </div>
    );
}

/* ========================================
   ФОРМА ЗАЯВКИ
   ======================================== */

function ContactSection() {
    const [form, setForm] = useState({
        name: '',
        phone: '',
        comment: '',
        consent: false,
    });
    const [submitted, setSubmitted] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [submitError, setSubmitError] = useState("");
    const [phoneError, setPhoneError] = useState("");

    function handleChange(event) {
        const { name, value, type, checked } = event.target;
        setForm((current) => ({
            ...current,
            [name]: type === 'checkbox' ? checked : value,
        }));
        if (name === 'phone') setPhoneError('');
    }

    async function handleSubmit(event) {
        event.preventDefault();
        if (submitting) return;

        const phoneDigits = form.phone.replace(/\D/g, '');
        if (phoneDigits.length !== 11 || !['7', '8'].includes(phoneDigits[0])) {
            setPhoneError('Заполните номер полностью: укажите 11 цифр, например +7 (900) 123-45-67.');
            return;
        }

        setSubmitting(true);
        setSubmitError("");
        try {
            const response = await fetch(`${API_URL}/public/leads`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: form.name.trim(),
                    phone: form.phone.trim(),
                    comment: form.comment.trim()
                })
            });
            if (!response.ok) throw new Error("HTTP " + response.status);
            setSubmitted(true);
        } catch {
            setSubmitError("Не удалось отправить заявку. Попробуйте ещё раз.");
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <section className="section contact-section" id="contact">
            <div className="container contact-layout">
                <div className="contact-copy">
                    <SectionHeading
                        eyebrow="МЫ НА СВЯЗИ"
                        title="Поможем выбрать подходящий курс"
                        description="Оставь контакты, и мы обсудим, какое направление подойдёт именно тебе или твоему ребёнку."
                    />

                    <p className="contact-promise">
                        <img
                            className="contact-support-icon"
                            src="/images/support_agent.png"
                            alt=""
                            aria-hidden="true"
                        />
                        <span>
                            Ответим на вопросы и поможем разобраться с обучением.
                        </span>
                    </p>
                </div>

                <div className="contact-form-card">
                    {submitted ? (
                        <div className="form-success">
                            <span className="form-success-icon">✨</span>
                            <h3>Спасибо за заявку!</h3>
                            <p>Заявка отправлена. Менеджер свяжется с тобой в ближайшее время.</p>
                            <button
                                type="button"
                                className="button button-secondary"
                                onClick={() => setSubmitted(false)}
                            >
                                Вернуться к форме
                            </button>
                        </div>
                    ) : (
                        <>
                            <span className="form-eyebrow">ОБРАТНЫЙ ЗВОНОК</span>
                            <h3>Давай знакомиться!</h3>
                            <p className="form-description">
                                <img
                                    className="contact-support-icon"
                                    src="/images/support_agent.png"
                                    alt=""
                                    aria-hidden="true"
                                />
                                <span>
                                    Оставь контакты — поможем разобраться с курсами и
                                    ответим на вопросы.
                                </span>
                            </p>

                            <form
                                className="contact-form"
                                onSubmit={handleSubmit}
                                noValidate
                            >
                                {submitError && <p className="form-field-error" role="alert">{submitError}</p>}
                                <label htmlFor="contact-name">
                                    Как к тебе обращаться?
                                </label>
                                <input
                                    id="contact-name"
                                    name="name"
                                    type="text"
                                    placeholder="Твоё имя"
                                    autoComplete="name"
                                    value={form.name}
                                    onChange={handleChange}
                                    required
                                />

                                <label htmlFor="contact-phone">
                                    Номер телефона
                                </label>
                                <input
                                    id="contact-phone"
                                    name="phone"
                                    type="tel"
                                    inputMode="tel"
                                    placeholder="+7 (___) ___-__-__"
                                    autoComplete="tel"
                                    maxLength={20}
                                    aria-invalid={Boolean(phoneError)}
                                    aria-describedby={phoneError ? 'contact-phone-error' : undefined}
                                    value={form.phone}
                                    onChange={handleChange}
                                    required
                                />
                                {phoneError && (
                                    <p id="contact-phone-error" className="form-field-error" role="alert">
                                        {phoneError}
                                    </p>
                                )}

                                <label htmlFor="contact-comment">
                                    Что тебя интересует?{' '}
                                    <span>(необязательно)</span>
                                </label>
                                <textarea
                                    id="contact-comment"
                                    name="comment"
                                    placeholder="Например, английский или программирование"
                                    value={form.comment}
                                    onChange={handleChange}
                                    rows="3"
                                />

                                <label className="form-consent">
                                    <input
                                        name="consent"
                                        type="checkbox"
                                        checked={form.consent}
                                        onChange={handleChange}
                                        required
                                    />
                                    <span>
                                        Я согласен(на) на обработку
                                        персональных данных для связи со мной
                                    </span>
                                </label>

                                <button
                                    type="submit"
                                    disabled={submitting}
                                    className="button button-primary button-large form-submit"
                                >
                                    Заказать звонок{' '}
                                    <span aria-hidden="true">→</span>
                                </button>
                            </form>
                        </>
                    )}
                </div>
            </div>
        </section>
    );
}

/* ========================================
   СТРАНИЦЫ
   ======================================== */

function HomePage() {
    const navigate = useNavigate();
    const { courses, sections, loading, error } = usePublicCatalog();

    return (
        <main>
            <section className="hero-section">
                <div className="hero-inner">
                    <div className="hero-copy">
                        <span className="eyebrow hero-eyebrow">
                            ТВОЙ ПУТЬ НАЧИНАЕТСЯ ЗДЕСЬ
                        </span>

                        <h1>
                            Образование для детей
                            <span> с 1 по 11 класс</span>
                        </h1>

                        <p className="hero-description">
                            Помогаем получать знания, открывать таланты и
                            уверенно идти к своим целям — шаг за шагом.
                        </p>

                        <div className="hero-actions">
                            <button
                                type="button"
                                className="button button-primary button-large"
                                onClick={() => scrollToSection('courses')}
                            >
                                Выбрать курс <span aria-hidden="true">→</span>
                            </button>

                            <button
                                type="button"
                                className="button button-secondary button-large"
                                onClick={() => navigate('/about')}
                            >
                                Как мы обучаем
                            </button>
                        </div>

                        <div className="hero-note">
                            <span className="hero-note-icon">✦</span>
                            <span>Новые знания начинаются с интереса</span>
                        </div>
                    </div>

                    <div className="hero-visual">
                        <div className="hero-visual-blob" />

                        <span
                            className="hero-decor hero-decor-star"
                            aria-hidden="true"
                        >
                            ✦
                        </span>
                        <span
                            className="hero-decor hero-decor-dot"
                            aria-hidden="true"
                        >
                            •
                        </span>
                        <span
                            className="hero-decor hero-decor-spark"
                            aria-hidden="true"
                        >
                            ✧
                        </span>

                        <div className="hero-mascot-card">
                            <div className="mascot-label">Твой помощник</div>

                            <img
                                className="mascot-image"
                                src="/images/corgi.png"
                                alt="Корги — маскот образовательной платформы"
                                fetchPriority="high"
                            />

                            <div className="mascot-caption">
                                <strong>Привет, друг!</strong>
                                <span>Готов к новым открытиям?</span>
                            </div>
                        </div>
                    </div>
                </div>

                <div className="hero-bottom-wave" aria-hidden="true" />
            </section>

            <section className="section directions-section">
                <div className="container">
                    <SectionHeading
                        eyebrow="ОТКРЫВАЙ НОВОЕ"
                        title="Большие идеи начинаются с любопытства"
                        description="Выбирай направление по душе: осваивай технологии или открывай для себя языки и культуры мира."
                    />

                    <DirectionsCarousel sections={sections} />
                </div>
            </section>

            <section className="section courses-section" id="courses">
                <div className="container">
                    <SectionHeading
                        eyebrow="НАШИ КУРСЫ"
                        title="Найди то, что увлекает именно тебя"
                        description="Начни с интересного курса, пробуй новое и постепенно открывай для себя целый мир знаний."
                    />

                    <div className="tile-grid">
                        {loading ? (
                            <p className="catalog-empty-state">
                                Загружаем курсы...
                            </p>
                        ) : error ? (
                            <p className="catalog-empty-state">
                                Не удалось загрузить курсы. Попробуйте обновить страницу.
                            </p>
                        ) : courses.length > 0 ? (
                            courses.slice(0, 2).map((course) => (
                                <CourseCard key={course.id} course={course} />
                            ))
                        ) : (
                            <p className="catalog-empty-state">
                                Курсы скоро появятся.
                            </p>
                        )}
                    </div>

                    <div className="section-bottom-action">
                        <button
                            type="button"
                            className="button button-secondary"
                            onClick={() => navigate('/courses')}
                        >
                            Смотреть все курсы <span aria-hidden="true">→</span>
                        </button>
                    </div>
                </div>
            </section>

            <section className="section about-section" id="about">
                <div className="container">
                    <SectionHeading
                        eyebrow="КАК УСТРОЕНО ОБУЧЕНИЕ"
                        title="Знания, которые ведут к цели"
                        description="Учись в удобном темпе, пробуй новое и следи за своими успехами. Мы поможем превратить обучение в увлекательный путь к большим достижениям."
                    />

                    <div className="benefits-grid">
                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-blue">
                                🧭
                            </div>
                            <h3>Понятный маршрут</h3>
                            <p>
                                Двигайся от простого к сложному и понимай, какой
                                следующий шаг поможет тебе развиваться.
                            </p>
                        </article>

                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-peach">
                                🧩
                            </div>
                            <h3>Практика и интерес</h3>
                            <p>
                                Закрепляй знания на заданиях, экспериментируй и
                                применяй то, что уже умеешь.
                            </p>
                        </article>

                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-lilac">
                                ⭐
                            </div>
                            <h3>Видимый прогресс</h3>
                            <p>
                                Замечай свои успехи, возвращайся к пройденному и
                                отмечай каждое новое достижение.
                            </p>
                        </article>
                    </div>
                </div>
            </section>

            <section className="section route-section" id="route">
                <div className="container route-layout">
                    <div className="route-copy">
                        <SectionHeading
                            eyebrow="ТВОЙ ЛИЧНЫЙ МАРШРУТ"
                            title="Не просто уроки — путь к твоим целям"
                            description="Осваивай темы, возвращайся к материалам и следи за своими успехами. Каждый новый навык — ещё одна ступенька вперёд."
                        />

                        <button
                            type="button"
                            className="button button-primary"
                            onClick={() => navigate('/courses')}
                        >
                            Начать свой путь <span aria-hidden="true">→</span>
                        </button>
                    </div>

                    <div className="route-visual">
                        <div className="route-line" />

                        <div className="route-step route-step-one">
                            <span className="route-step-icon">🌱</span>
                            <div>
                                <strong>Первый шаг</strong>
                                <span>Знакомишься с новой темой</span>
                            </div>
                            <span className="route-step-number">01</span>
                        </div>

                        <div className="route-step route-step-two">
                            <span className="route-step-icon">🚀</span>
                            <div>
                                <strong>Пробуешь и учишься</strong>
                                <span>Выполняешь задания и практикуешься</span>
                            </div>
                            <span className="route-step-number">02</span>
                        </div>

                        <div className="route-step route-step-three">
                            <span className="route-step-icon">🏆</span>
                            <div>
                                <strong>Достигаешь цели</strong>
                                <span>Видишь, как много уже умеешь</span>
                            </div>
                            <span className="route-step-number">03</span>
                        </div>
                    </div>
                </div>
            </section>

            

            <ContactSection />
        </main>
    );
}

function CatalogPage() {
    const location = useLocation();
    const navigate = useNavigate();
    const { courses, sections, loading, error } = usePublicCatalog();

    const selectedCategory = new URLSearchParams(location.search).get(
        'category'
    );

    const filters = [
        { id: 'all', label: 'Все' },
        ...sections.map((section) => ({
            id: String(section.id),
            label: section.name,
        })),
    ];

    const activeCategory = filters.some(
        (filter) => filter.id === selectedCategory
    )
        ? selectedCategory
        : 'all';

    const visibleCourses = courses.filter(
        (course) =>
            activeCategory === 'all' ||
            course.categoryId === activeCategory
    );

    function changeFilter(categoryId) {
        const search =
            categoryId === 'all' ? '' : `?category=${categoryId}`;

        navigate(`/courses${search}`, { replace: true });
    }

    return (
        <main className="inner-page">
            <section className="section catalog-section">
                <div className="container">
                    <div className="page-intro">
                        <SectionHeading
                            eyebrow="КАТАЛОГ ОБУЧЕНИЯ"
                            title="Выбирай свой следующий шаг"
                            description="Выбирай интересное направление, знакомься с курсами и начинай двигаться к новым знаниям."
                        />
                    </div>

                    <div
                        className="catalog-filters"
                        role="group"
                        aria-label="Фильтр курсов по направлению"
                    >
                        {filters.map((filter) => (
                            <button
                                key={filter.id}
                                type="button"
                                className={`button ${
                                    activeCategory === filter.id
                                        ? 'button-primary'
                                        : 'button-secondary'
                                }`}
                                aria-pressed={activeCategory === filter.id}
                                onClick={() => changeFilter(filter.id)}
                            >
                                {filter.label}
                            </button>
                        ))}
                    </div>

                    {loading ? (
                        <p className="catalog-empty-state">
                            Загружаем каталог...
                        </p>
                    ) : error ? (
                        <p className="catalog-empty-state">
                            Не удалось загрузить каталог. Попробуйте обновить страницу.
                        </p>
                    ) : visibleCourses.length > 0 ? (
                        <div className="tile-grid">
                            {visibleCourses.map((course) => (
                                <CourseCard key={course.id} course={course} />
                            ))}
                        </div>
                    ) : (
                        <p className="catalog-empty-state">
                            В этом направлении пока нет доступных курсов.
                        </p>
                    )}
                </div>
            </section>

            <ContactSection />
        </main>
    );
}

function CoursePage() {
    const { courseId } = useParams();
    const goToSection = useGoToSection();
    const { courses, loading, error } = usePublicCatalog();

    if (loading) {
        return (
            <main className="inner-page">
                <section className="section">
                    <div className="container">
                        <p className="catalog-empty-state">
                            Загружаем информацию о курсе...
                        </p>
                    </div>
                </section>
            </main>
        );
    }

    if (error) {
        return (
            <main className="inner-page">
                <section className="section">
                    <div className="container">
                        <p className="catalog-empty-state">
                            Не удалось загрузить информацию о курсе.
                        </p>
                        <Link to="/courses" className="back-link">
                            Все курсы
                        </Link>
                    </div>
                </section>
            </main>
        );
    }

    const course = courses.find((item) => item.id === String(courseId));

    if (!course) {
        return <NotFoundPage />;
    }

    return (
        <main className="inner-page">
            <section className="section">
                <div className="container">
                    <Link to="/courses" className="back-link">
                        <span aria-hidden="true">←</span> Все курсы
                    </Link>

                    <div className={`course-detail-hero course-detail-${course.color}`}>
                        <div className="course-detail-copy">
                            <span className="course-category">
                                {course.category}
                            </span>
                            <h1>{course.title}</h1>
                            <p>{course.details}</p>
                            <button
                                type="button"
                                className="button button-primary button-large"
                                onClick={() => goToSection("contact")}
                            >
                                Узнать подробнее{" "}
                                <span aria-hidden="true">→</span>
                            </button>
                        </div>

                        <div className="course-detail-art">
                            <img src={course.image} alt={course.title} />
                        </div>
                    </div>

                    <div className="course-detail-content">
                        <SectionHeading
                            eyebrow="ПРОГРАММА КУРСА"
                            title={course.contentTitle}
                            description={course.contentDescription}
                        />

                        <div className="course-features">
                            {course.features.map((feature, index) => (
                                <div
                                    className="course-feature"
                                    key={`${course.id}-${index}`}
                                >
                                    <span className="course-feature-check">
                                        {String(index + 1).padStart(2, "0")}
                                    </span>
                                    <span>{feature}</span>
                                </div>
                            ))}
                        </div>
                    </div>
                </div>
            </section>

            <ContactSection />
        </main>
    );
}

function AboutPage() {
    const navigate = useNavigate();

    return (
        <main className="about-page">
            <section className="section about-intro-section">
                <div className="container">
                    <SectionHeading
                        eyebrow="О НАС"
                        title="Обучение, в котором интересно расти"
                        description="«Путь знаний» — онлайн-платформа для учеников 1–11 класса. Помогаем детям знакомиться с технологиями и иностранными языками, учиться в удобном темпе и видеть собственный прогресс."
                    />
                    <div className="about-story-grid">
                        <article className="about-story-card">
                            <span aria-hidden="true">🧭</span>
                            <h3>Понятный маршрут</h3>
                            <p>Курсы разделены на последовательные уроки. Ученик видит, с чего начать и к чему перейти дальше.</p>
                        </article>
                        <article className="about-story-card">
                            <span aria-hidden="true">🧩</span>
                            <h3>Практика вместо скучной теории</h3>
                            <p>Задания помогают применять знания, пробовать решения и закреплять материал на практике.</p>
                        </article>
                        <article className="about-story-card">
                            <span aria-hidden="true">🌱</span>
                            <h3>Поддержка на каждом этапе</h3>
                            <p>Диагностика, рекомендации, персональное расписание и обратная связь помогают выстроить учебный процесс.</p>
                        </article>
                    </div>
                </div>
            </section>

            <section className="section about-section">
                <div className="container">
                    <SectionHeading
                        eyebrow="КАК МЫ ОБУЧАЕМ"
                        title="Знания, которые ведут к цели"
                        description="Учись в удобном темпе, пробуй новое и следи за своими успехами."
                    />
                    <div className="benefits-grid">
                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-blue">🧭</div>
                            <h3>Понятный маршрут</h3>
                            <p>Двигайся от простого к сложному и понимай, какой следующий шаг поможет развиваться.</p>
                        </article>
                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-peach">🧩</div>
                            <h3>Практика и интерес</h3>
                            <p>Закрепляй знания на заданиях, экспериментируй и применяй то, что уже умеешь.</p>
                        </article>
                        <article className="benefit-card">
                            <div className="benefit-icon benefit-icon-lilac">⭐</div>
                            <h3>Видимый прогресс</h3>
                            <p>Замечай успехи, возвращайся к пройденному и отмечай каждое новое достижение.</p>
                        </article>
                    </div>
                    <div className="section-bottom-action">
                        <button type="button" className="button button-primary" onClick={() => navigate('/courses')}>
                            Перейти к курсам <span aria-hidden="true">→</span>
                        </button>
                    </div>
                </div>
            </section>
        </main>
    );
}

function ContactPage() {
    return (
        <main className="contact-page">
            <section className="section contact-intro-section">
                <div className="container">
                    <SectionHeading
                        eyebrow="КОНТАКТЫ"
                        title="Давайте обсудим обучение"
                        description="Оставьте номер телефона — мы свяжемся с вами, ответим на вопросы и поможем разобраться с выбором курса."
                    />
                </div>
            </section>
            <ContactSection />
        </main>
    );
}

function NotFoundPage() {
    return (
        <main className="section not-found-page">
            <div className="container not-found-content">
                <span className="not-found-emoji">🧭</span>
                <span className="eyebrow">ПОХОЖЕ, МЫ СВЕРНУЛИ НЕ ТУДА</span>
                <h1>Такой страницы пока нет</h1>
                <p>Но мы можем вернуться на главную и продолжить путь оттуда.</p>
                <Link to="/" className="button button-primary">
                    На главную <span aria-hidden="true">→</span>
                </Link>
            </div>
        </main>
    );
}

/* ========================================
   КОРНЕВОЙ КОМПОНЕНТ
   ======================================== */

export default function PublicSite({ page = 'home' }) {
    const location = useLocation();

    useEffect(() => {
        if (location.hash) {
            const id = location.hash.slice(1);
            const timeout = window.setTimeout(() => scrollToSection(id), 100);

            return () => window.clearTimeout(timeout);
        }

        window.scrollTo({ top: 0, behavior: 'instant' });
    }, [location.pathname, location.hash]);

    let content;

    if (page === 'catalog') {
        content = <CatalogPage />;
    } else if (page === 'about') {
        content = <AboutPage />;
    } else if (page === 'contacts') {
        content = <ContactPage />;
    } else if (page === 'course') {
        content = <CoursePage />;
    } else if (page === 'not-found') {
        content = <NotFoundPage />;
    } else {
        content = <HomePage />;
    }

    return (
        <div className="public-site">
            <Header />
            {content}
            <Footer />
            <TelegramButton />
        </div>
    );
}
