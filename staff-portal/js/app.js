document.addEventListener('DOMContentLoaded', () => {
    // State
    const state = {
        token: localStorage.getItem('staff_token'),
        currentView: 'dashboard',
        user: null
    };

    // Elements
    const loginScreen = document.getElementById('login-screen');
    const dashboard = document.getElementById('dashboard');
    const loginForm = document.getElementById('login-form');
    const loginError = document.getElementById('login-error');
    const logoutBtn = document.getElementById('logout-btn');
    const navLinks = document.querySelectorAll('.nav-link');
    const views = document.querySelectorAll('.view-section');
    const pageTitle = document.getElementById('page-title');

    // Init
    init();

    function init() {
        if (state.token) {
            showDashboard();
        } else {
            showLogin();
        }
        setupEventListeners();
    }

    function setupEventListeners() {
        loginForm.addEventListener('submit', handleLogin);
        logoutBtn.addEventListener('click', handleLogout);

        navLinks.forEach(link => {
            link.addEventListener('click', (e) => {
                e.preventDefault();
                const viewName = link.getAttribute('data-view');
                if (viewName) switchView(viewName);
            });
        });

        // Search listener
        const searchInput = document.getElementById('student-search');
        if (searchInput) {
            searchInput.addEventListener('input', debounce(handleSearch, 300));
        }
    }

    async function handleLogin(e) {
        e.preventDefault();
        const username = e.target.username.value;
        const password = e.target.password.value;
        loginError.style.display = 'none';

        try {
            const data = await API.login(username, password);
            state.token = data.token;
            localStorage.setItem('staff_token', data.token);
            showDashboard();
        } catch (err) {
            loginError.textContent = err.message || 'Invalid credentials';
            loginError.style.display = 'block';
        }
    }

    function handleLogout() {
        state.token = null;
        localStorage.removeItem('staff_token');
        showLogin();
    }

    function showLogin() {
        loginScreen.style.display = 'flex';
        dashboard.classList.add('hidden');
    }

    async function showDashboard() {
        loginScreen.style.display = 'none';
        dashboard.classList.remove('hidden');
        loadDashboardData();
    }

    function switchView(viewName) {
        // Update Nav
        navLinks.forEach(link => {
            if (link.getAttribute('data-view') === viewName) {
                link.classList.add('active');
            } else {
                link.classList.remove('active');
            }
        });

        // Update View
        views.forEach(view => {
            if (view.id === `view-${viewName}`) {
                view.classList.remove('hidden');
            } else {
                view.classList.add('hidden');
            }
        });

        state.currentView = viewName;
        pageTitle.textContent = viewName.charAt(0).toUpperCase() + viewName.slice(1);

        loadViewData(viewName);
    }

    async function loadDashboardData() {
        try {
            // Fetch stats (mock or real)
            // Example: API.getStudentCounts()
            const counts = await API.getStudentCounts(null, state.token);
            document.getElementById('total-students-count').textContent = counts.totalCount || 0;
            // Other stats would need other endpoints
        } catch (e) {
            console.error('Failed to load dashboard stats', e);
        }
    }

    async function loadViewData(view) {
        if (view === 'students') {
            loadStudents();
        }
    }

    async function loadStudents() {
        try {
            const response = await API.getStudents(state.token);
            const students = response.students || [];
            renderStudentsTable(students);
        } catch (e) {
            console.error('Failed to load students', e);
        }
    }

    async function handleSearch(e) {
        const query = e.target.value;
        if (!query) {
            loadStudents();
            return;
        }
        try {
            const response = await API.searchStudents(query, state.token);
            renderStudentsTable(response.students || []);
        } catch (e) {
            console.error('Search failed', e);
        }
    }

    function renderStudentsTable(students) {
        const tbody = document.querySelector('#students-table tbody');
        tbody.innerHTML = '';

        students.forEach(student => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>${student.id}</td>
                <td>${student.name}</td>
                <td>${student.dept || '-'}</td>
                <td>${student.year || '-'}</td>
                <td><span class="badge ${student.isEnabled ? 'badge-success' : 'badge-danger'}">${student.isEnabled ? 'Active' : 'Disabled'}</span></td>
                <td>
                    <button class="btn-primary" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;" onclick="handleEdit('${student.id}')">Edit</button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    }

    function debounce(func, wait) {
        let timeout;
        return function executedFunction(...args) {
            const later = () => {
                clearTimeout(timeout);
                func(...args);
            };
            clearTimeout(timeout);
            timeout = setTimeout(later, wait);
        };
    }
});
