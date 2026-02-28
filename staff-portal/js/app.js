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

    // Init
    init();

    function init() {
        const path = window.location.pathname;
        const isLoginPage = path.endsWith('index.html') || path.endsWith('/');

        if (state.token && state.token !== 'null' && state.token !== 'undefined') {
            if (isLoginPage) {
                window.location.replace('dashboard.html');
                return;
            }
            setupStaticListeners();
            routeByPath(path);
        } else {
            if (!isLoginPage) {
                window.location.replace('index.html');
                return;
            }
            setupLoginListeners();
        }
    }

    function setupLoginListeners() {
        if (loginForm) loginForm.addEventListener('submit', handleLogin);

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
        if (closeForgotBtn) closeForgotBtn.addEventListener('click', () => forgotModal.classList.add('hidden'));
        window.addEventListener('click', (e) => { if (e.target === forgotModal) forgotModal.classList.add('hidden'); });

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
    }

    function setupStaticListeners() {
        if (logoutBtn) logoutBtn.addEventListener('click', handleLogout);

        window.addEventListener('click', (event) => {
            if (event.target.classList.contains('modal')) {
                event.target.classList.add('hidden');
            }
        });
    }

    function routeByPath(path) {
        if (path.includes('dashboard')) {
            loadDashboardData();
        } else if (path.includes('students')) {
            const searchInput = document.getElementById('student-search');
            if (searchInput) searchInput.addEventListener('input', debounce(handleSearch, 300));
            bindStudentModals();
            loadStudents();
        } else if (path.includes('staffs')) {
            bindStaffModals();
            loadStaffs();
        } else if (path.includes('attendance')) {
            loadAttendance();
        } else if (path.includes('food')) {
            loadFoodStats();
        }
    }

    async function handleLogin(e) {
        e.preventDefault();
        const username = e.target.username.value;
        const password = e.target.password.value;
        loginError.style.display = 'none';

        try {
            const data = await API.login(username, password);
            if (!data.success) throw new Error(data.message || 'Invalid credentials');
            if (!data.token) throw new Error('No token received');

            state.token = data.token;
            localStorage.setItem('staff_token', data.token);
            window.location.replace('dashboard.html');
        } catch (err) {
            loginError.textContent = err.message || 'Invalid credentials';
            loginError.style.display = 'block';
        }
    }

    function handleLogout() {
        state.token = null;
        localStorage.removeItem('staff_token');
        window.location.replace('index.html');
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
        } else if (view === 'staffs') {
            loadStaffs();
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

            const container = document.getElementById('attendance-content');
            if (!response.success || !response.attendanceData || response.attendanceData.length === 0) {
                container.innerHTML = '<div class="empty-state">No attendance data available</div>';
                return;
            }

            let html = `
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
            document.getElementById('attendance-content').innerHTML = '<div class="empty-state">Failed to load attendance data</div>';
        }
    }

    async function loadFoodStats() {
        try {
            console.log('Fetching food stats...');
            const stats = await API.getFoodStats(state.token);
            console.log('Food Stats:', stats);

            const container = document.getElementById('food-content');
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
            document.getElementById('food-content').innerHTML = '<div class="empty-state">Failed to load food statistics</div>';
        }
    }

    async function loadStudents() {
        const loadingEl = document.getElementById('students-loading');
        const tableContainer = document.querySelector('#view-students .table-container');

        try {
            loadingEl.classList.remove('hidden');
            tableContainer.classList.add('hidden');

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
            renderStudentsTable([]);
        } finally {
            loadingEl.classList.add('hidden');
            tableContainer.classList.remove('hidden');
        }
    }

    async function handleSearch(e) {
        const query = e.target.value;
        const loadingEl = document.getElementById('students-loading');
        const tableContainer = document.querySelector('#view-students .table-container');
        if (!query) {
            loadStudents();
            return;
        }

        try {
            loadingEl.classList.remove('hidden');
            tableContainer.classList.add('hidden');
            const response = await API.searchStudents(query, state.token);
            renderStudentsTable(response.students || []);
        } catch (e) {
            console.error('Search failed', e);
            renderStudentsTable([]);
        } finally {
            loadingEl.classList.add('hidden');
            tableContainer.classList.remove('hidden');
        }
    }

    function renderStudentsTable(students) {
        const tbody = document.querySelector('#students-table tbody');
        tbody.innerHTML = '';

        if (!students || students.length === 0) {
            tbody.innerHTML = `<tr><td colspan="6" class="empty-state">No students found</td></tr>`;
            return;
        }

        students.forEach(student => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td>${student.id}</td>
                <td>${student.name}</td>
                <td>${student.dept || '-'}</td>
                <td>${student.year || '-'}</td>
                <td><span class="badge ${student.enabled ? 'badge-success' : 'badge-danger'}">${student.enabled ? 'Active' : 'Disabled'}</span></td>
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

    function bindStudentModals() {
        // Edit Modal
        const editModal = document.getElementById('edit-student-modal');
        const editForm = document.getElementById('edit-student-form');
        document.getElementById('close-edit-modal').onclick = () => editModal.classList.add('hidden');
        document.getElementById('cancel-edit-btn').onclick = () => editModal.classList.add('hidden');

        window.handleEdit = (studentId) => {
            const student = state.studentsList.find(s => s.id === studentId);
            if (!student) return;
            document.getElementById('edit-student-id').value = student.id;
            document.getElementById('edit-name').value = student.name;
            document.getElementById('edit-dept').value = student.dept || 'CSE';
            document.getElementById('edit-year').value = student.year || '1';
            document.getElementById('edit-gender').value = student.gender || 'MALE';
            editModal.classList.remove('hidden');
        };

        if (editForm) {
            editForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const id = document.getElementById('edit-student-id').value;
                const dept = document.getElementById('edit-dept').value;
                const year = document.getElementById('edit-year').value;
                const gender = document.getElementById('edit-gender').value;

                try {
                    await API.updateStudent(id, { newDept: dept, newYear: parseInt(year), newGender: gender }, state.token);
                    alert('Student updated successfully');
                    editModal.classList.add('hidden');
                    loadStudents();
                } catch (err) {
                    alert('Failed to update student: ' + err.message);
                }
            });
        }

        // Add Modal
        const addModal = document.getElementById('add-student-modal');
        const addForm = document.getElementById('add-student-form');
        const addError = document.getElementById('add-student-error');

        document.getElementById('open-add-modal-btn').onclick = () => { addForm.reset(); addError.style.display = 'none'; addModal.classList.remove('hidden'); };
        document.getElementById('close-add-modal').onclick = () => addModal.classList.add('hidden');
        document.getElementById('cancel-add-btn').onclick = () => addModal.classList.add('hidden');

        if (addForm) {
            addForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const submitBtn = document.getElementById('submit-add-btn');
                submitBtn.textContent = 'Adding...'; submitBtn.disabled = true; addError.style.display = 'none';
                try {
                    const payload = {
                        id: document.getElementById('add-regno').value.trim(),
                        name: document.getElementById('add-name').value.trim(),
                        dept: document.getElementById('add-dept').value,
                        year: parseInt(document.getElementById('add-year').value),
                        gender: document.getElementById('add-gender').value
                    };
                    const response = await API.addStudent(payload, state.token);
                    if (response.success === false) throw new Error(response.message || 'Failed');
                    addModal.classList.add('hidden');
                    loadStudents();
                } catch (err) {
                    addError.textContent = err.message || 'Error occurred';
                    addError.style.display = 'block';
                } finally {
                    submitBtn.textContent = 'Add Student'; submitBtn.disabled = false;
                }
            });
        }

        // Bulk Add Modal
        const bulkAddModal = document.getElementById('bulk-add-student-modal');
        const bulkAddForm = document.getElementById('bulk-add-student-form');
        const bulkAddError = document.getElementById('bulk-add-student-error');

        document.getElementById('open-bulk-add-modal-btn').onclick = () => { bulkAddForm.reset(); bulkAddError.style.display = 'none'; bulkAddModal.classList.remove('hidden'); };
        document.getElementById('close-bulk-add-modal').onclick = () => bulkAddModal.classList.add('hidden');
        document.getElementById('cancel-bulk-add-btn').onclick = () => bulkAddModal.classList.add('hidden');

        if (bulkAddForm) {
            bulkAddForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const submitBtn = document.getElementById('submit-bulk-add-btn');
                const rawJson = document.getElementById('bulk-add-json').value.trim();
                bulkAddError.style.display = 'none';
                if (!rawJson) { bulkAddError.textContent = 'Empty JSON'; bulkAddError.style.display = 'block'; return; }

                let parsedData;
                try { parsedData = JSON.parse(rawJson); } catch (e) { bulkAddError.textContent = 'Invalid JSON: ' + e.message; bulkAddError.style.display = 'block'; return; }
                if (!Array.isArray(parsedData)) { bulkAddError.textContent = 'Must be an array of objects'; bulkAddError.style.display = 'block'; return; }

                submitBtn.textContent = 'Uploading...'; submitBtn.disabled = true;
                try {
                    const res = await API.bulkAddStudents({ students: parsedData }, state.token);
                    if (res.success === false) throw new Error(res.message);
                    bulkAddModal.classList.add('hidden');
                    loadStudents();
                    alert(`Successfully added ${parsedData.length} students`);
                } catch (err) {
                    bulkAddError.textContent = err.message || 'Upload failed';
                    bulkAddError.style.display = 'block';
                } finally {
                    submitBtn.textContent = 'Upload Students'; submitBtn.disabled = false;
                }
            });
        }
        function bindStudentModals() {
            // ... (existing student modal code remains, ending at that block)
        }

        async function loadStaffs() {
            const loadingEl = document.getElementById('staffs-loading');
            const tableContainer = document.querySelector('#view-staffs .table-container');

            if (!loadingEl || !tableContainer) return;

            try {
                loadingEl.classList.remove('hidden');
                tableContainer.classList.add('hidden');

                const response = await API.getStaffs(state.token);

                let staffs = [];
                if (response.data && response.data.staffs) staffs = response.data.staffs;
                else if (response.staffs) staffs = response.staffs;
                else if (Array.isArray(response)) staffs = response;
                else if (response.data && Array.isArray(response.data)) staffs = response.data;

                state.staffsList = staffs;
                renderStaffsTable(staffs);
            } catch (e) {
                console.error('Failed to load staffs', e);
                renderStaffsTable([]);
            } finally {
                loadingEl.classList.add('hidden');
                tableContainer.classList.remove('hidden');
            }
        }

        function renderStaffsTable(staffs) {
            const tbody = document.querySelector('#staffs-table tbody');
            if (!tbody) return;
            tbody.innerHTML = '';

            if (!staffs || staffs.length === 0) {
                tbody.innerHTML = `<tr><td colspan="7" class="empty-state">No staffs found</td></tr>`;
                return;
            }

            staffs.forEach(staff => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                <td>${staff.id}</td>
                <td>${staff.name}</td>
                <td><span class="badge ${staff.role === 'STAFF_ADMIN' ? 'badge-warning' : 'badge-success'}">${staff.role}</span></td>
                <td>${staff.gender || '-'}</td>
                <td>${staff.department || '-'}</td>
                <td><span class="badge ${staff.enabled ? 'badge-success' : 'badge-danger'}">${staff.enabled ? 'Active' : 'Disabled'}</span></td>
                <td>
                    <button class="btn-primary" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;" onclick="handleEditStaff('${staff.id}')">Edit</button>
                    <!-- <button class="btn-secondary" style="padding: 0.25rem 0.5rem; font-size: 0.8rem; border-color: var(--error); color: var(--error);" onclick="handleDeleteStaff('${staff.id}')">Delete</button> -->
                </td>
            `;
                tbody.appendChild(tr);
            });
        }

        function bindStaffModals() {
            // Edit Staff Modal
            const editModal = document.getElementById('edit-staff-modal');
            const editForm = document.getElementById('edit-staff-form');

            if (document.getElementById('close-edit-staff-modal')) document.getElementById('close-edit-staff-modal').onclick = () => editModal.classList.add('hidden');
            if (document.getElementById('cancel-edit-staff-btn')) document.getElementById('cancel-edit-staff-btn').onclick = () => editModal.classList.add('hidden');

            window.handleEditStaff = (staffId) => {
                const staff = state.staffsList.find(s => s.id === staffId);
                if (!staff) return;
                document.getElementById('edit-staff-id').value = staff.id;
                document.getElementById('edit-staff-name').value = staff.name;
                document.getElementById('edit-staff-role').value = staff.role;
                document.getElementById('edit-staff-gender').value = staff.gender || '';
                document.getElementById('edit-staff-dept').value = staff.department || '';
                document.getElementById('edit-staff-phone').value = staff.phoneNumber || '';
                editModal.classList.remove('hidden');
            };

            if (editForm) {
                editForm.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const id = document.getElementById('edit-staff-id').value;
                    const role = document.getElementById('edit-staff-role').value;
                    const gender = document.getElementById('edit-staff-gender').value;
                    const dept = document.getElementById('edit-staff-dept').value;
                    const phone = document.getElementById('edit-staff-phone').value;

                    try {
                        await API.updateStaff({ targetId: id, role, gender: gender || null, department: dept || null, phoneNumber: phone || null }, state.token);
                        alert('Staff updated successfully');
                        editModal.classList.add('hidden');
                        loadStaffs();
                    } catch (err) {
                        alert('Failed to update staff: ' + err.message);
                    }
                });
            }

            // Add Staff Modal
            const addModal = document.getElementById('add-staff-modal');
            const addForm = document.getElementById('add-staff-form');
            const addError = document.getElementById('add-staff-error');

            if (document.getElementById('open-add-staff-modal-btn')) document.getElementById('open-add-staff-modal-btn').onclick = () => { addForm.reset(); addError.style.display = 'none'; addModal.classList.remove('hidden'); };
            if (document.getElementById('close-add-staff-modal')) document.getElementById('close-add-staff-modal').onclick = () => addModal.classList.add('hidden');
            if (document.getElementById('cancel-add-staff-btn')) document.getElementById('cancel-add-staff-btn').onclick = () => addModal.classList.add('hidden');

            if (addForm) {
                addForm.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const submitBtn = document.getElementById('submit-add-staff-btn');
                    submitBtn.textContent = 'Adding...'; submitBtn.disabled = true; addError.style.display = 'none';
                    try {
                        const genderVal = document.getElementById('add-staff-gender').value;
                        const deptVal = document.getElementById('add-staff-dept').value;
                        const phoneVal = document.getElementById('add-staff-phone').value;

                        const payload = {
                            id: document.getElementById('add-staff-id').value.trim(),
                            name: document.getElementById('add-staff-name').value.trim(),
                            role: document.getElementById('add-staff-role').value,
                            gender: genderVal || null,
                            department: deptVal || null,
                            phoneNumber: phoneVal || null
                        };
                        const response = await API.addStaff(payload, state.token);
                        if (response.success === false) throw new Error(response.message || 'Failed');
                        addModal.classList.add('hidden');
                        loadStaffs();
                    } catch (err) {
                        addError.textContent = err.message || 'Error occurred';
                        addError.style.display = 'block';
                    } finally {
                        submitBtn.textContent = 'Add Staff'; submitBtn.disabled = false;
                    }
                });
            }
        }

    });

