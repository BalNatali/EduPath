const API_URL = 'http://localhost:8080/api';
const API_ORIGIN = API_URL.replace(/\/api\/?$/, '');

// Скачиваю закрытый файл только с действующим токеном пользователя.
async function downloadProtectedFile(url, fileName) {
    const token = localStorage.getItem('edupath_token');

    if (!token) {
        throw new Error('Необходимо войти в аккаунт.');
    }

    if (!url || typeof url !== 'string') {
        throw new Error('Ссылка на файл отсутствует.');
    }

    const response = await fetch(
        url.startsWith('http') ? url : `${API_ORIGIN}${url}`,
        {
            method: 'GET',
            headers: {
                Authorization: `Bearer ${token}`,
            },
        }
    );

    if (!response.ok) {
        let message = 'Не удалось скачать файл.';

        try {
            const data = await response.json();
            message = data.message || data.error || message;
        } catch {
            // Сохраняю стандартное сообщение, если сервер вернул не JSON.
        }

        throw new Error(message);
    }

    const blob = await response.blob();
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');

    link.href = objectUrl;
    link.download = fileName || 'Файл';
    document.body.appendChild(link);
    link.click();
    link.remove();

    window.setTimeout(() => {
        URL.revokeObjectURL(objectUrl);
    }, 1000);
}

// Скачиваю материалы уроков и заданий по защищённым ссылкам API.
export async function downloadPrivateFile(downloadUrl, fileName) {
    return downloadProtectedFile(downloadUrl, fileName);
}

// Скачиваю закрытый файл ответа ученика или проверки преподавателя.
export async function downloadPrivateAssignmentFile(
    attemptId,
    fileType,
    fileName
) {
    if (!attemptId || !['submission', 'teacher'].includes(fileType)) {
        throw new Error('Некорректные данные файла.');
    }

    return downloadProtectedFile(
        `${API_URL}/assignment-files/${attemptId}/${fileType}`,
        fileName
    );
}
