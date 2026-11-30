// Беру адрес сервера из переменной окружения, а при её отсутствии использую локальный.
export const SERVER_URL = (import.meta.env.VITE_SERVER_URL || 'http://localhost:8080').replace(/\/$/, '');

// Формирую базовый адрес REST API.
export const API_URL = `${SERVER_URL}/api`;
