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

    forgotPassword: async (email) => {
        const response = await fetch(`${API_BASE_URL}/auth/forgot-password`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, platform: 'WEB' })
        });
        if (!response.ok) {
            const err = await response.json();
            throw new Error(err.message || 'Failed to send reset link');
        }
        return response.json();
    },

    resetPassword: async (token, newPassword) => {
        const response = await fetch(`${API_BASE_URL}/auth/reset-password`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ token, newPassword })
        });
        if (!response.ok) {
            const err = await response.json();
            throw new Error(err.message || 'Failed to reset password');
        }
        return response.json();
    },

    getStudents: async (token) => {
        return request('/admin/manage/students', token);
    },

    searchStudents: async (query, token) => {
        return request(`/admin/manage/search?query=${encodeURIComponent(query)}`, token);
    },

    getStudentCounts: async (dept, token) => {
        const url = dept ? `/admin/manage/students/counts?dept=${encodeURIComponent(dept)}` : '/admin/manage/students/counts';
        return request(url, token);
    },

    addStudent: async (studentData, token) => {
        return request('/admin/manage/add-single', token, 'POST', studentData);
    },

    bulkAddStudents: async (bulkData, token) => {
        return request('/admin/manage/add-bundle', token, 'POST', bulkData);
    },

    getStaffs: async (token) => {
        return request('/admin/manage/staffs', token);
    },

    addStaff: async (staffData, token) => {
        return request('/admin/manage/staffs', token, 'POST', staffData);
    },

    updateStaff: async (updateData, token) => {
        return request('/admin/manage/staffs', token, 'PUT', updateData);
    },

    removeStaff: async (staffId, token) => {
        return request(`/admin/manage/staffs/${staffId}`, token, 'DELETE');
    },


    updateStudent: async (targetId, updateData, token) => {
        // updateData should contain newYear, newDept, newGender
        const body = {
            targetId: targetId,
            ...updateData
        };
        return request('/admin/manage/student/update', token, 'PUT', body);
    },

    getAttendance: async (token) => {
        return request('/get_attendance', token, 'POST', {});
    },

    getFoodStats: async (token) => {
        return request('/smart/stats/tomorrow', token);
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
        if (!window.isReloading) {
            window.isReloading = true;
            window.location.reload();
        }
        throw new Error('Session expired');
    }
    if (!response.ok) {
        const errorData = await response.json();
        throw new Error(errorData.message || 'Request failed');
    }
    return response.json();
}
