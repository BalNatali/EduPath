import { lazy, StrictMode, Suspense } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Route, Routes } from 'react-router-dom';

import './index.css';
import AuthPage from './AuthPage.jsx';
import PublicSite from './PublicSite.jsx';

// Удаляю просроченный или повреждённый токен, чтобы пользователь сразу попал на страницу входа.
function clearExpiredToken() {
    const token = localStorage.getItem('edupath_token');

    if (!token) return;

    try {
        const payload = JSON.parse(
            atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))
        );

        if (!payload.exp || payload.exp * 1000 <= Date.now()) {
            throw new Error('expired');
        }
    } catch {
        localStorage.removeItem('edupath_token');
        localStorage.removeItem('edupath_user');
    }
}

clearExpiredToken();

// Загружаю тяжёлые разделы только при переходе на них, чтобы сайт открывался быстрее.
const AdminPage = lazy(() => import('./AdminPage.jsx'));
const CabinetPage = lazy(() => import('./CabinetPage.jsx'));
const CrmPage = lazy(() => import('./CrmPage.jsx'));
const TeacherReviewPage = lazy(() => import('./TeacherReviewPage.jsx'));

// Подключаю публичный сайт, авторизацию, личный кабинет и CRM.
function Root() {
    return (
        <BrowserRouter>
            <Suspense fallback={<div className="page-loader">Загрузка...</div>}>
                <Routes>
                    <Route
                        path="/"
                        element={<PublicSite page="home" />}
                    />

                    <Route
                        path="/courses"
                        element={<PublicSite page="catalog" />}
                    />

                    <Route
                        path="/about"
                        element={<PublicSite page="about" />}
                    />

                    <Route
                        path="/contacts"
                        element={<PublicSite page="contacts" />}
                    />

                    <Route
                        path="/courses/:courseId"
                        element={<PublicSite page="course" />}
                    />

                    <Route
                        path="/login"
                        element={<AuthPage />}
                    />

                    <Route
                        path="/admin"
                        element={<AdminPage />}
                    />

                    <Route
                        path="/crm/*"
                        element={<CrmPage />}
                    />

                    <Route
                        path="/teacher"
                        element={<TeacherReviewPage />}
                    />

                    <Route
                        path="/app/*"
                        element={<CabinetPage />}
                    />

                    <Route
                        path="*"
                        element={<PublicSite page="not-found" />}
                    />
                </Routes>
            </Suspense>
        </BrowserRouter>
    );
}

export default Root;

createRoot(document.getElementById('root')).render(
    <StrictMode>
        <Root />
    </StrictMode>
);