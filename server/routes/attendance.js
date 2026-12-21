const express = require('express');
const router = express.Router();
const supabase = require('../supabaseClient');
const { authenticate, requireRole } = require('../middleware/auth');
const { generateUniqueFingerprintId } = require('../utils/idGenerator');

// Helper to format dates as dd/mm/yyyy
function formatDate(date) {
    const day = String(date.getDate()).padStart(2, '0');
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const year = date.getFullYear();
    return `${day}/${month}/${year}`;
}

// Helper to format dates as yyyy-mm-dd
function formatDateISO(date) {
    const day = String(date.getDate()).padStart(2, '0');
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const year = date.getFullYear();
    return `${year}-${month}-${day}`;
}

// POST /api/attendance/mark
// Public endpoint to check in / check out using profile's uid
router.post('/mark', async (req, res) => {
    const { uid } = req.body;
    if (!uid) {
        return res.status(400).json({ error: "Missing uid parameter" });
    }

    try {
        // Find matching profile
        const { data: profile, error: profileErr } = await supabase
            .from('profiles')
            .select('id, uid')
            .eq('uid', uid)
            .single();

        if (profileErr || !profile) {
            return res.status(404).json({ error: "Profile not found for the given uid" });
        }

        const now = new Date();
        const startOfDay = new Date(now.getFullYear(), now.getMonth(), now.getDate()).toISOString();
        const endOfDay = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 23, 59, 59, 999).toISOString();

        // Find existing attendance record for today
        let { data: row, error: fetchErr } = await supabase
            .from('daily_attendance')
            .select('*')
            .eq('profile', profile.id)
            .gte('arrived_at', startOfDay)
            .lte('arrived_at', endOfDay)
            .order('arrived_at', { ascending: false })
            .limit(1)
            .maybeSingle();

        if (fetchErr) throw fetchErr;

        if (!row) {
            // Checkin: Create new record for today
            const { data: newRow, error: insertErr } = await supabase
                .from('daily_attendance')
                .insert([{
                    profile: profile.id,
                    arrived_at: now.toISOString(),
                    departed_at: null,
                    present: false
                }])
                .select()
                .single();

            if (insertErr) throw insertErr;
            return res.json({ success: true, event: "checkin", data: newRow });
        }

        if (row.present === true) {
            return res.status(400).json({ error: "Attendance already complete. User has already checked out for today." });
        }

        // Checkout: Add departed_at and mark present as true
        const { data: updatedRow, error: updateErr } = await supabase
            .from('daily_attendance')
            .update({
                departed_at: now.toISOString(),
                present: true
            })
            .eq('id', row.id)
            .select()
            .single();

        if (updateErr) throw updateErr;
        return res.json({ success: true, event: "checkout", data: updatedRow });
    } catch (err) {
        console.error("Mark Attendance Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// GET /api/attendance/employees
// Fetch all profiles for the admin directory list (Admin only)
router.get('/employees', authenticate, requireRole('admin'), async (req, res) => {
    try {
        const { data: profiles, error } = await supabase
            .from('profiles')
            .select('id, email, full_name, role, uid, current_schedule, new_schedule')
            .order('full_name', { ascending: true });

        if (error) throw error;
        res.json(profiles);
    } catch (err) {
        console.error("Fetch Employees Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// GET /api/attendance/user/:userId/week
// Fetch present dates for the current week (Monday - Sunday) for a user
router.get('/user/:userId/week', authenticate, async (req, res) => {
    const { userId } = req.params;

    if (req.user.id !== userId && req.role !== 'admin') {
        return res.status(403).json({ error: "Access denied." });
    }

    try {
        const today = new Date();
        const currentDay = today.getDay(); // 0 is Sunday, 1 is Monday, ..., 6 is Saturday
        const distanceToMonday = currentDay === 0 ? -6 : 1 - currentDay;
        const monday = new Date(today);
        monday.setDate(today.getDate() + distanceToMonday);
        monday.setHours(0, 0, 0, 0);

        const sunday = new Date(monday);
        sunday.setDate(monday.getDate() + 6);
        sunday.setHours(23, 59, 59, 999);

        // Fetch present records from daily_attendance within this week
        const { data: rows, error: daErr } = await supabase
            .from('daily_attendance')
            .select('arrived_at, present')
            .eq('profile', userId)
            .gte('arrived_at', monday.toISOString())
            .lte('arrived_at', sunday.toISOString())
            .eq('present', true);

        if (daErr) throw daErr;

        const presentDates = (rows || []).map(r => formatDateISO(new Date(r.arrived_at)));
        res.json(Array.from(new Set(presentDates)));
    } catch (err) {
        console.error("Fetch Weekly Attendance Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// GET /api/attendance/user/:userId/history
// Fetch schedule and day logs for a user (Admin or Self)
router.get('/user/:userId/history', authenticate, async (req, res) => {
    const { userId } = req.params;

    if (req.user.id !== userId && req.role !== 'admin') {
        return res.status(403).json({ error: "Access denied. Only admins can view other user history." });
    }

    try {
        // 1. Fetch user's current_schedule
        const { data: profile, error: profErr } = await supabase
            .from('profiles')
            .select('id, current_schedule')
            .eq('id', userId)
            .single();

        if (profErr || !profile) {
            return res.status(404).json({ error: "Profile not found" });
        }

        // 2. Fetch all daily_attendance records for this user
        const { data: rows, error: daErr } = await supabase
            .from('daily_attendance')
            .select('id, arrived_at, departed_at, present')
            .eq('profile', userId)
            .not('arrived_at', 'is', null)
            .order('arrived_at', { ascending: true });

        if (daErr) throw daErr;

        const logs = (rows || []).map(r => {
            const arrivedDate = new Date(r.arrived_at);
            const dateStr = formatDateISO(arrivedDate);
            return {
                id: r.id,
                date: dateStr,
                arrived_at: r.arrived_at,
                departed_at: r.departed_at,
                present: r.present
            };
        });

        res.json({
            current_schedule: profile.current_schedule,
            logs: logs
        });
    } catch (err) {
        console.error("Fetch History Attendance Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// POST / GET /api/attendance/cron-trigger
// Scheduled trigger endpoint for the daily midnight rollover
const rolloverHandler = async (req, res) => {
    try {
        const result = await runDailyRolloverInternal();
        res.json({ success: true, message: "Rollover executed successfully", ...result });
    } catch (err) {
        console.error("Cron Trigger Rollover Error:", err);
        res.status(500).json({ error: err.message });
    }
};

router.post('/cron-trigger', rolloverHandler);
router.get('/cron-trigger', rolloverHandler);

// Daily rollover helper function
async function runDailyRolloverInternal() {
    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    const dateStr = formatDate(yesterday);

    console.log(`Running daily attendance rollover for date: ${dateStr}`);

    // Check if this date already exists in year_attendance
    const { data: existing, error: existErr } = await supabase
        .from('year_attendance')
        .select('serial_no')
        .eq('date', dateStr)
        .maybeSingle();

    if (existErr) throw existErr;

    if (existing) {
        return { skipped: true, reason: `Rollover already executed for ${dateStr}` };
    }

    // Fetch all present rows from daily_attendance
    const { data: presentRows, error: fetchErr } = await supabase
        .from('daily_attendance')
        .select('id')
        .eq('present', true);

    if (fetchErr) throw fetchErr;

    const presentIds = (presentRows || []).map(row => Number(row.id));

    // Insert new row into year_attendance
    const { error: insertErr } = await supabase
        .from('year_attendance')
        .insert([{
            date: dateStr,
            attendance: presentIds
        }]);

    if (insertErr) throw insertErr;

    console.log(`Archived ${presentIds.length} present employees in year_attendance for ${dateStr}.`);

    // Check end-of-year archiving (yesterday was Dec 31st)
    if (yesterday.getMonth() === 11 && yesterday.getDate() === 31) {
        await archiveYearToSupabaseBucketInternal(yesterday.getFullYear());
    }

    return { skipped: false, date: dateStr, attendeesCount: presentIds.length };
}

// End-of-year archiving helper function
async function archiveYearToSupabaseBucketInternal(year) {
    console.log(`Starting year-end archiving for ${year}...`);

    // Fetch all year_attendance rows
    const { data: records, error: fetchErr } = await supabase
        .from('year_attendance')
        .select('*');

    if (fetchErr) throw fetchErr;

    // Fetch daily_attendance joined with profiles to build a mapping of serial id -> profile uid
    const { data: attendanceMapping, error: mapErr } = await supabase
        .from('daily_attendance')
        .select(`
            id,
            profiles ( uid )
        `);

    if (mapErr) throw mapErr;

    const idToUidMap = {};
    (attendanceMapping || []).forEach(row => {
        if (row.profiles && row.profiles.uid) {
            idToUidMap[row.id] = row.profiles.uid;
        }
    });

    // Format records for JSON output
    const jsonRecords = (records || []).map(rec => {
        const parts = rec.date.split('/');
        const formattedDate = `${parts[2]}-${parts[1]}-${parts[0]}`; // yyyy-mm-dd
        const attendees = (rec.attendance || []).map(id => idToUidMap[id] || `unknown_${id}`);

        return {
            date: formattedDate,
            attendees: attendees
        };
    });

    const archiveData = {
        year: year,
        records: jsonRecords
    };

    const jsonString = JSON.stringify(archiveData, null, 2);

    // List buckets and create 'attendance' if it doesn't exist
    const { data: buckets, error: listErr } = await supabase.storage.listBuckets();
    if (listErr) throw listErr;

    if (!buckets.find(b => b.name === 'attendance')) {
        console.log("Bucket 'attendance' not found. Creating it...");
        const { error: createErr } = await supabase.storage.createBucket('attendance', { public: true });
        if (createErr) throw createErr;
    }

    // Upload JSON files
    const path1 = `${year}.json`;
    const path2 = `${year}.json/${year}.json`;

    const uploadOptions = {
        contentType: 'application/json',
        upsert: true
    };

    // Upload to 'attendance/YYYY.json'
    const { error: uploadErr1 } = await supabase.storage
        .from('attendance')
        .upload(path1, Buffer.from(jsonString), uploadOptions);

    if (uploadErr1) console.error(`Failed to upload to path1 ${path1}:`, uploadErr1.message);

    // Upload to 'attendance/YYYY.json/YYYY.json'
    const { error: uploadErr2 } = await supabase.storage
        .from('attendance')
        .upload(path2, Buffer.from(jsonString), uploadOptions);

    if (uploadErr2) console.error(`Failed to upload to path2 ${path2}:`, uploadErr2.message);

    console.log(`Uploaded year ${year} archive data to Supabase storage successfully.`);

    // Clear year_attendance table for the new year
    const { error: clearErr } = await supabase
        .from('year_attendance')
        .delete()
        .gte('serial_no', 0);

    if (clearErr) {
        console.error("Failed to clear year_attendance table:", clearErr.message);
    }
}

// ---------------------------------------------------------------------------
// Schedule Management Endpoints
// ---------------------------------------------------------------------------

// PUT /api/attendance/schedule/:userId
// Updates new_schedule for an employee or admin self.
// Admins can edit self or employees.
// Admins cannot edit other admins (can only view).
// Employees cannot edit any schedule.
router.put('/schedule/:userId', authenticate, async (req, res) => {
    const { userId } = req.params;
    const { schedule } = req.body;

    try {
        if (req.role !== 'admin') {
            return res.status(403).json({ error: "Forbidden. Employees cannot edit schedules." });
        }

        // Fetch target profile
        const { data: targetProfile, error: targetErr } = await supabase
            .from('profiles')
            .select('id, role')
            .eq('id', userId)
            .single();

        if (targetErr || !targetProfile) {
            return res.status(404).json({ error: "Target profile not found" });
        }

        // Target is another admin
        if (targetProfile.role === 'admin' && targetProfile.id !== req.user.id) {
            return res.status(403).json({ error: "Admins can only view other admins' schedules, not edit them." });
        }

        // Update target profile's new_schedule
        const { data: updated, error: updateErr } = await supabase
            .from('profiles')
            .update({
                new_schedule: schedule
            })
            .eq('id', userId)
            .select('id, email, full_name, role, uid, current_schedule, new_schedule')
            .single();

        if (updateErr) throw updateErr;

        res.json({
            success: true,
            message: "Schedule proposal updated successfully",
            profile: updated
        });
    } catch (err) {
        console.error("Update Schedule Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// POST /api/attendance/schedule/approve
// Authenticated user approves their own pending schedule proposal.
// current_schedule becomes new_schedule, and new_schedule is reset to null.
router.post('/schedule/approve', authenticate, async (req, res) => {
    try {
        const { data: profile, error: fetchErr } = await supabase
            .from('profiles')
            .select('id, current_schedule, new_schedule')
            .eq('id', req.user.id)
            .single();

        if (fetchErr || !profile) {
            return res.status(404).json({ error: "Profile not found" });
        }

        if (!profile.new_schedule) {
            return res.status(400).json({ error: "No pending schedule to approve." });
        }

        const { data: updated, error: updateErr } = await supabase
            .from('profiles')
            .update({
                current_schedule: profile.new_schedule,
                new_schedule: null
            })
            .eq('id', req.user.id)
            .select('id, email, full_name, role, uid, current_schedule, new_schedule')
            .single();

        if (updateErr) throw updateErr;

        res.json({
            success: true,
            message: "Schedule approved successfully",
            profile: updated
        });
    } catch (err) {
        console.error("Approve Schedule Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// POST /api/attendance/schedule/reject
// Authenticated user rejects their own pending schedule proposal.
// new_schedule is cleared to null.
router.post('/schedule/reject', authenticate, async (req, res) => {
    try {
        const { data: updated, error: updateErr } = await supabase
            .from('profiles')
            .update({
                new_schedule: null
            })
            .eq('id', req.user.id)
            .select('id, email, full_name, role, uid, current_schedule, new_schedule')
            .single();

        if (updateErr) throw updateErr;

        res.json({
            success: true,
            message: "Schedule proposal rejected",
            profile: updated
        });
    } catch (err) {
        console.error("Reject Schedule Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// ---------------------------------------------------------------------------
// Fingerprint Management Endpoints
// ---------------------------------------------------------------------------

// GET /api/attendance/fingerprints
// Returns all fingerprints for the authenticated user (omits template_data)
router.get('/fingerprints', authenticate, async (req, res) => {
    try {
        const { data: fingerprints, error } = await supabase
            .from('fingerprints')
            .select('id, name, profile_id, created_at, updated_at')
            .eq('profile_id', req.user.id)
            .order('created_at', { ascending: false });

        if (error) throw error;
        res.json(fingerprints || []);
    } catch (err) {
        console.error("Get Fingerprints Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// POST /api/attendance/fingerprints
// Registers a new fingerprint template with a unique 16-digit ID
router.post('/fingerprints', authenticate, async (req, res) => {
    const { name, template_data, profile_id } = req.body;

    if (!template_data) {
        return res.status(400).json({ error: "Missing template_data" });
    }

    try {
        let targetProfileId = req.user.id;
        if (profile_id && profile_id !== req.user.id && req.role === 'admin') {
            targetProfileId = profile_id;
        }

        const fingerprintId = await generateUniqueFingerprintId(supabase);

        const { data, error } = await supabase
            .from('fingerprints')
            .insert([{
                id: fingerprintId,
                profile_id: targetProfileId,
                name: name ? name.trim() : 'Fingerprint 1',
                template_data: template_data,
                created_at: new Date().toISOString(),
                updated_at: new Date().toISOString()
            }])
            .select('id, name, profile_id, created_at, updated_at')
            .single();

        if (error) throw error;

        res.status(201).json({
            success: true,
            message: "Fingerprint registered successfully",
            fingerprint: data
        });
    } catch (err) {
        console.error("Register Fingerprint Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// PUT /api/attendance/fingerprints/:id/rename
// Renames a fingerprint. Requester must be owner or admin.
router.put('/fingerprints/:id/rename', authenticate, async (req, res) => {
    const { id } = req.params;
    const { name } = req.body;

    if (!name || !name.trim()) {
        return res.status(400).json({ error: "Name is required" });
    }

    try {
        const { data: fp, error: fpErr } = await supabase
            .from('fingerprints')
            .select('id, profile_id')
            .eq('id', id)
            .single();

        if (fpErr || !fp) {
            return res.status(404).json({ error: "Fingerprint not found" });
        }

        if (fp.profile_id !== req.user.id && req.role !== 'admin') {
            return res.status(403).json({ error: "Unauthorized to rename this fingerprint" });
        }

        const { data: updated, error: updateErr } = await supabase
            .from('fingerprints')
            .update({
                name: name.trim(),
                updated_at: new Date().toISOString()
            })
            .eq('id', id)
            .select('id, name, profile_id, updated_at')
            .single();

        if (updateErr) throw updateErr;

        res.json({
            success: true,
            message: "Fingerprint renamed successfully",
            fingerprint: updated
        });
    } catch (err) {
        console.error("Rename Fingerprint Error:", err);
        res.status(500).json({ error: err.message });
    }
});

// DELETE /api/attendance/fingerprints/:id
// Deletes a fingerprint. Requester must be owner or admin.
router.delete('/fingerprints/:id', authenticate, async (req, res) => {
    const { id } = req.params;

    try {
        const { data: fp, error: fpErr } = await supabase
            .from('fingerprints')
            .select('id, profile_id')
            .eq('id', id)
            .single();

        if (fpErr || !fp) {
            return res.status(404).json({ error: "Fingerprint not found" });
        }

        if (fp.profile_id !== req.user.id && req.role !== 'admin') {
            return res.status(403).json({ error: "Unauthorized to delete this fingerprint" });
        }

        const { error: deleteErr } = await supabase
            .from('fingerprints')
            .delete()
            .eq('id', id);

        if (deleteErr) throw deleteErr;

        res.json({
            success: true,
            message: "Fingerprint deleted successfully"
        });
    } catch (err) {
        console.error("Delete Fingerprint Error:", err);
        res.status(500).json({ error: err.message });
    }
});

module.exports = {
    router,
    runDailyRolloverInternal
};
