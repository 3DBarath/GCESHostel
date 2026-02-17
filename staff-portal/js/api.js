const API_BASE_URL = 'http://localhost:8080/api';

const API = {
    login: async (username, password) => {
        const response = await fetch(`${API_BASE_URL}/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ id: username, password })
        });
        if (!response.ok) throw new Error('Login failed');
        return response.json();
    },

    getStudents: async (token) => {
        return request('/admin/students', token);
    },

    searchStudents: async (query, token) => {
        return request(`/admin/students/search?query=${encodeURIComponent(query)}`, token);
    },

    getStudentCounts: async (dept, token) => {
        const url = dept ? `/admin/students/counts?dept=${encodeURIComponent(dept)}` : '/admin/students/counts';
        return request(url, token);
    },

    addStudent: async (studentData, token) => {
        return request('/admin/students/single', token, 'POST', studentData);
    },

    bulkAddStudents: async (bulkData, token) => {
        return request('/admin/students/bundle', token, 'POST', bulkData);
    },

    // Add other endpoints as needed
};

async function request(endpoint, token, method = 'GET', body = null) {
    const headers = {
        'Authorization': `Bearer ${token}`,
        'Content-Type': 'application/json'
    };

    const config = {
        method,
        headers,
    };

    if (body) {
        config.body = JSON.stringify(body);
    }

    const response = await fetch(`${API_BASE_URL}${endpoint}`, config);
    if (response.status === 401) {
        // Handle unauthorized (logout)
        localStorage.removeItem('staff_token');
        window.location.reload();
        throw new Error('Session expired');
    }
    if (!response.ok) {
        const errorData = await response.json();
        throw new Error(errorData.message || 'Request failed');
    }
    return response.json();
}
