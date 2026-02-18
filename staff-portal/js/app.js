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

    // Forgot Password Logic
    const forgotLink = document.getElementById('forgot-password-link');
    const forgotModal = document.getElementById('forgot-password-modal');
    const closeForgotBtn = document.getElementById('close-forgot-modal');
    const forgotForm = document.getElementById('forgot-password-form');
    const forgotMessage = document.getElementById('forgot-message');

    if (forgotLink) {
        forgotLink.addEventListener('click', (e) => {
            e.preventDefault();
            forgotModal.classList.remove('hidden');
            forgotMessage.style.display = 'none';
            forgotForm.reset();
        });
    }

    if (closeForgotBtn) {
        closeForgotBtn.addEventListener('click', () => {
            forgotModal.classList.add('hidden');
        });
    }

    window.addEventListener('click', (e) => {
        if (e.target === forgotModal) {
            forgotModal.classList.add('hidden');
        }
    });

    if (forgotForm) {
        forgotForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const email = document.getElementById('forgot-email').value;
            forgotMessage.style.display = 'none';
            forgotMessage.className = '';

            try {
                const response = await API.forgotPassword(email);
                forgotMessage.textContent = response.message || 'Reset link sent to your email.';
                forgotMessage.style.color = 'green';
                forgotMessage.style.display = 'block';
            } catch (err) {
                forgotMessage.textContent = err.message || 'Failed to send reset link.';
                forgotMessage.style.color = 'var(--error)';
                forgotMessage.style.display = 'block';
            }
        });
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
            console.log('Fetching dashboard data...');
            const counts = await API.getStudentCounts(null, state.token);
            console.log('Dashboard counts:', counts);

            // Check if counts structure matches what we expect
            if (counts && counts.data) {
                // Adjust based on ApiResponse wrapper if needed
                console.log('Counts data:', counts.data);
            }

            document.getElementById('total-students-count').textContent = counts.totalCount || counts.data?.totalCount || 0;
            // Other stats would need other endpoints
        } catch (e) {
            console.error('Failed to load dashboard stats', e);
        }
    }

    async function loadViewData(view) {
        console.log('Loading view:', view);
        if (view === 'students') {
            loadStudents();
        } else if (view === 'attendance') {
            loadAttendance();
        } else if (view === 'food') {
            loadFoodStats();
        }
    }

    async function loadAttendance() {
        try {
            console.log('Fetching attendance...');
            const response = await API.getAttendance(state.token);
            console.log('Attendance Data:', response);

            const container = document.getElementById('view-attendance');
            if (!response.success || !response.attendanceData) {
                container.innerHTML = '<h3>Attendance Records</h3><p>No data available</p>';
                return;
            }

            let html = `
                <h3>Attendance Records</h3>
                <div class="table-container">
                    <table>
                        <thead>
                            <tr>
                                <th>Year</th>
                                <th>Dept</th>
                                <th>Gender</th>
                                <th>Count</th>
                            </tr>
                        </thead>
                        <tbody>
            `;

            response.attendanceData.forEach(row => {
                html += `
                    <tr>
                        <td>${row.year}</td>
                        <td>${row.dept}</td>
                        <td>${row.gender}</td>
                        <td>${row.totalDeptWise}</td>
                    </tr>
                `;
            });

            html += `
                        </tbody>
                    </table>
                </div>
            `;
            container.innerHTML = html;

        } catch (e) {
            console.error('Failed to load attendance', e);
            document.getElementById('view-attendance').innerHTML = '<h3>Attendance Records</h3><p class="error">Failed to load data</p>';
        }
    }

    async function loadFoodStats() {
        try {
            console.log('Fetching food stats...');
            const stats = await API.getFoodStats(state.token);
            console.log('Food Stats:', stats);

            const container = document.getElementById('view-food');
            // Stats structure from DailyMessStatsDto is quite large, let's show summary
            // total_bf, total_ln, total_dn

            container.innerHTML = `
                <h3>Food Statistics (Tomorrow)</h3>
                <div class="stats-grid">
                    <div class="stat-card">
                        <div class="stat-label">Breakfast</div>
                        <div class="stat-value">${stats.total_bf || 0}</div>
                        <div class="stat-detail">M: ${stats.male_bf || 0} | F: ${stats.female_bf || 0}</div>
                    </div>
                    <div class="stat-card">
                        <div class="stat-label">Lunch</div>
                        <div class="stat-value">${stats.total_ln || 0}</div>
                        <div class="stat-detail">M: ${stats.male_ln || 0} | F: ${stats.female_ln || 0}</div>
                    </div>
                    <div class="stat-card">
                        <div class="stat-label">Dinner</div>
                        <div class="stat-value">${stats.total_dn || 0}</div>
                        <div class="stat-detail">M: ${stats.male_dn || 0} | F: ${stats.female_dn || 0}</div>
                    </div>
                </div>
                
                <h4>Detailed Verification Stats</h4>
                 <div class="table-container">
                    <table>
                        <thead>
                            <tr>
                                <th>Meal</th>
                                <th>Gender</th>
                                <th>Total</th>
                                <th>Verified</th>
                                <th>Auto</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr><td>Breakfast</td><td>Male</td><td>${stats.male_bf}</td><td>${stats.male_bf_verified}</td><td>${stats.male_bf_auto}</td></tr>
                            <tr><td>Breakfast</td><td>Female</td><td>${stats.female_bf}</td><td>${stats.female_bf_verified}</td><td>${stats.female_bf_auto}</td></tr>
                            <tr><td>Lunch</td><td>Male</td><td>${stats.male_ln}</td><td>${stats.male_ln_verified}</td><td>${stats.male_ln_auto}</td></tr>
                            <tr><td>Lunch</td><td>Female</td><td>${stats.female_ln}</td><td>${stats.female_ln_verified}</td><td>${stats.female_ln_auto}</td></tr>
                            <tr><td>Dinner</td><td>Male</td><td>${stats.male_dn}</td><td>${stats.male_dn_verified}</td><td>${stats.male_dn_auto}</td></tr>
                            <tr><td>Dinner</td><td>Female</td><td>${stats.female_dn}</td><td>${stats.female_dn_verified}</td><td>${stats.female_dn_auto}</td></tr>
                        </tbody>
                    </table>
                </div>
             `;

        } catch (e) {
            console.error('Failed to load food stats', e);
            document.getElementById('view-food').innerHTML = '<h3>Food Statistics</h3><p class="error">Failed to load data</p>';
        }
    }

    async function loadStudents() {
        try {
            console.log('Fetching students...');
            const response = await API.getStudents(state.token);
            console.log('Students API Response:', response);

            // Handle ApiResponse wrapper or direct array
            let students = [];
            if (response.data && response.data.students) {
                students = response.data.students;
            } else if (response.students) {
                students = response.students;
            } else if (Array.isArray(response)) {
                students = response;
            } else if (response.data && Array.isArray(response.data)) {
                students = response.data;
            }

            state.studentsList = students; // Save for edit
            console.log('Parsed students:', students);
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

    // Modal Logic
    const editModal = document.getElementById('edit-student-modal');
    const editForm = document.getElementById('edit-student-form');
    const closeModalBtn = document.querySelector('.close-modal');
    const cancelModalBtn = document.querySelector('.close-modal-btn');

    // Make handleEdit global so onclick works
    window.handleEdit = (studentId) => {
        // Find student data from the table or fetch it
        // For simplicity, we can fetch details or use data from the row if available.
        // Let's assume we need to fetch details to get the latest.
        openEditModal(studentId);
    };

    async function openEditModal(studentId) {
        try {
            const student = state.studentsList.find(s => s.id === studentId);
            if (!student) {
                alert('Student details not found');
                return;
            }

            document.getElementById('edit-student-id').value = student.id;
            document.getElementById('edit-name').value = student.name;
            document.getElementById('edit-dept').value = student.dept || 'CSE';
            document.getElementById('edit-year').value = student.year || '1';
            document.getElementById('edit-gender').value = student.gender || 'MALE';

            editModal.classList.remove('hidden');
        } catch (e) {
            console.error(e);
        }
    }

    // Close Modal
    function closeEditModal() {
        editModal.classList.add('hidden');
    }

    if (closeModalBtn) closeModalBtn.onclick = closeEditModal;
    if (cancelModalBtn) cancelModalBtn.onclick = closeEditModal;

    // Click outside to close
    window.onclick = (event) => {
        if (event.target == editModal) {
            closeEditModal();
        }
    };

    // Handle Form Submit
    if (editForm) {
        editForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('edit-student-id').value;
            const dept = document.getElementById('edit-dept').value;
            const year = document.getElementById('edit-year').value;
            const gender = document.getElementById('edit-gender').value;

            try {
                const response = await API.updateStudent(id, {
                    newDept: dept,
                    newYear: parseInt(year),
                    newGender: gender
                }, state.token);

                alert('Student updated successfully');
                closeEditModal();
                loadStudents(); // Refresh list
            } catch (err) {
                alert('Failed to update student: ' + err.message);
            }
        });
    }

});

// To store students for edit access
// We need to modify `loadStudents` to save to `state.studentsMap` or similar.

