
import { useState } from 'react';
import './StudentSubmissionFileUpload.css';
import { API_URL } from './config.js';


// Загружаю файл ученика и передаю ссылку в форму ответа.
export default function StudentSubmissionFileUpload({
                                                        assignmentId,
                                                        onUploaded,
                                                    }) {
    const [uploading, setUploading] = useState(false);
    const [fileName, setFileName] = useState('');
    const [error, setError] = useState('');

    async function handleFileChange(event) {
        const file = event.target.files?.[0];

        if (!file) return;

        setError('');
        setFileName('');

        if (file.size > 50 * 1024 * 1024) {
            setError('Файл слишком большой. Максимальный размер — 50 МБ. Уменьши файл или отправь проект ZIP-архивом.');
            event.target.value = '';
            return;
        }

        const formData = new FormData();
        formData.append('file', file);

        setUploading(true);

        try {
            const token = localStorage.getItem('edupath_token');

            const response = await fetch(
                `${API_URL}/assignments/${encodeURIComponent(assignmentId)}/submission-file`,
                {
                    method: 'POST',
                    headers: token
                        ? { Authorization: `Bearer ${token}` }
                        : {},
                    body: formData,
                }
            );

            const contentType =
                response.headers.get('content-type') || '';

            const data = contentType.includes('application/json')
                ? await response.json()
                : null;

            if (!response.ok) {
                const serverMessage =
                    data?.detail ||
                    data?.message ||
                    data?.error;

                const fallbackMessage = {
                    401: 'Войди в аккаунт заново, чтобы прикрепить файл.',
                    403: 'Нет доступа к отправке файла. Проверь, что ты вошёл в свой ученический аккаунт.',
                    413: 'Файл слишком большой. Максимальный размер — 50 МБ. Отправь проект ZIP-архивом.',
                    415: 'Этот формат файла не поддерживается. Проверь разрешённые форматы задания.'
                }[response.status];

                throw new Error(
                    serverMessage && !['Bad Request', 'Internal Server Error'].includes(serverMessage)
                        ? serverMessage
                        : fallbackMessage || 'Не удалось загрузить файл. Попробуй ещё раз.'
                );
            }

            if (!data?.fileUrl) {
                throw new Error('Сервер не вернул ссылку на файл.');
            }

            onUploaded?.(data.fileUrl);
            setFileName(data.fileName || file.name);
        } catch (uploadError) {
            const message = uploadError instanceof TypeError
                ? 'Не удалось связаться с сервером. Проверь подключение к интернету и попробуй ещё раз.'
                : uploadError.message || 'Не удалось загрузить файл. Попробуй ещё раз.';

            setError(message);
            event.target.value = '';
        } finally {
            setUploading(false);
        }
    }

    return (
        <div className="submission-upload">
            <label className="cabinet-field submission-upload__field">
                <span>Или прикрепи файл с устройства</span>

                <input
                    type="file"
                    accept=".pdf,.doc,.docx,.ppt,.pptx,.xls,.xlsx,.txt,.zip,.sb3,.rbxl,.rbxlx,.rbxm,.rbxmx,.lua,.py,.js,.mjs,.ts,.html,.css,.java,.c,.cpp,.h,.hpp,.cs,.go,.rs,.php,.kt,.swift,.png,.jpg,.jpeg"
                    onChange={handleFileChange}
                    disabled={uploading}
                />
            </label>

            {uploading && (
                <p className="submission-upload__status">
                    Загружаю файл…
                </p>
            )}

            {fileName && (
                <p className="submission-upload__success">
                    Файл прикреплён: {fileName}
                </p>
            )}

            {error && (
                <p
                    className="submission-upload__error"
                    role="alert"
                >
                    {error}
                </p>
            )}

            <p className="submission-upload__hint">
                Максимальный размер файла — 50 МБ. Проект из нескольких файлов можно отправить ZIP-архивом.
            </p>
        </div>
    );
}
