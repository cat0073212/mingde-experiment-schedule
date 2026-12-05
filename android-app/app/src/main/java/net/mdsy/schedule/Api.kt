package net.mdsy.schedule

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(message: String, val code: String? = null) : Exception(message)

/** 轻量 tRPC v11 客户端：对接现有排课系统 /api/trpc（superjson 简单包装） */
object Api {
    // NAS 上已部署的排课系统地址
    const val BASE_URL = "http://sys1.mdsy.net:1234"

    @Volatile
    var token: String? = null

    private fun request(path: String, input: JSONObject?, post: Boolean): Any? {
        var url = "$BASE_URL/api/trpc/$path"
        if (!post && input != null) {
            val wrapper = JSONObject().put("json", input)
            url += "?input=" + URLEncoder.encode(wrapper.toString(), "UTF-8")
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 25000
            requestMethod = if (post) "POST" else "GET"
            token?.let { setRequestProperty("x-auth-token", it) }
            if (post) {
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                doOutput = true
            }
        }
        try {
            if (post) {
                val body = JSONObject().put("json", input ?: JSONObject()).toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader(Charsets.UTF_8).use(BufferedReader::readText)
            val root = JSONObject(text)
            if (root.has("error")) {
                val errJson = root.getJSONObject("error").optJSONObject("json")
                    ?: root.getJSONObject("error")
                val message = errJson.optString("message", "操作失败，请稍后重试")
                val errCode = errJson.optJSONObject("data")?.optString("code")
                if (errCode == "UNAUTHORIZED") token = null
                throw ApiException(message.ifBlank { "操作失败，请稍后重试（$code）" }, errCode)
            }
            val data = root.getJSONObject("result").getJSONObject("data")
            return if (data.isNull("json")) null else data.get("json")
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException("无法连接服务器，请检查网络后重试")
        } finally {
            conn.disconnect()
        }
    }

    private fun obj(v: Any?): JSONObject = v as? JSONObject ?: JSONObject()

    // ---------- 认证 ----------

    fun login(employeeId: String, password: String, isAdmin: Boolean): Pair<String, User> {
        val input = if (isAdmin)
            JSONObject().put("username", employeeId).put("password", password)
        else
            JSONObject().put("employeeId", employeeId).put("password", password)
        val res = obj(request(if (isAdmin) "auth.adminLogin" else "auth.login", input, true))
        val token = res.getString("token")
        return token to jsonToUser(res.getJSONObject("user"))
    }

    fun me(): User? {
        val res = request("auth.me", null, false) ?: return null
        return if (res is JSONObject) jsonToUser(res) else null
    }

    // ---------- 课程 ----------

    fun listCourses(): List<Course> {
        val arr = request("course.list", null, false) as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { jsonToCourse(arr.getJSONObject(it)) }
    }

    fun createCourse(
        courseName: String, teacherName: String, classInfo: String,
        rooms: List<String>, weekdays: List<String>, periods: List<String>,
        weekLabels: List<String>, studentCount: Int,
    ): Int {
        val input = JSONObject()
            .put("courseName", courseName)
            .put("teacherName", teacherName)
            .put("classInfo", classInfo)
            .put("rooms", JSONArray(rooms))
            .put("weekdays", JSONArray(weekdays))
            .put("periods", JSONArray(periods))
            .put("weekLabels", JSONArray(weekLabels))
            .put("studentCount", studentCount)
        val res = obj(request("course.create", input, true))
        return res.optInt("count", 0)
    }

    fun updateCourse(
        id: Long, courseName: String, classInfo: String,
        room: String, weekday: String, period: String,
        weekLabels: List<String>, studentCount: Int, teacherName: String?,
    ) {
        val input = JSONObject()
            .put("id", id)
            .put("courseName", courseName)
            .put("classInfo", classInfo)
            .put("room", room)
            .put("weekday", weekday)
            .put("period", period)
            .put("weekLabels", JSONArray(weekLabels))
            .put("studentCount", studentCount)
        if (teacherName != null) input.put("teacherName", teacherName)
        request("course.update", input, true)
    }

    fun deleteCourse(id: Long) {
        request("course.delete", JSONObject().put("id", id), true)
    }

    // ---------- 设置 ----------

    fun getSettings(): Settings = jsonToSettings(obj(request("settings.list", null, false)))

    // ---------- 管理中心 ----------
    fun listUsers(): List<AdminUser> {
        val arr = request("admin.listUsers", null, false) as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            AdminUser(
                id = o.optLong("id"), name = o.optString("name"),
                employeeId = o.optString("employeeId"), phone = o.optString("phone"),
                role = o.optString("role"), canSchedule = o.optInt("canSchedule", 1),
            )
        }
    }

    fun createUser(name: String, employeeId: String, phone: String, password: String) {
        request("admin.createUser", JSONObject()
            .put("name", name).put("employeeId", employeeId)
            .put("phone", phone).put("password", password), true)
    }

    fun updateUser(id: Long, name: String, employeeId: String, phone: String, password: String) {
        val input = JSONObject().put("id", id).put("name", name)
            .put("employeeId", employeeId).put("phone", phone)
        if (password.isNotBlank()) input.put("password", password)
        request("admin.updateUser", input, true)
    }

    fun deleteUser(id: Long) {
        request("admin.deleteUser", JSONObject().put("id", id), true)
    }

    fun setSchedulePermission(id: Long, enabled: Boolean) {
        request("admin.toggleSchedulePermission", JSONObject()
            .put("id", id).put("canSchedule", if (enabled) 1 else 0), true)
    }

    fun updateSettings(settings: Settings) {
        request("settings.batchUpdate", JSONObject()
            .put("siteTitle", settings.siteTitle).put("subtitle", settings.subtitle)
            .put("noticeText", settings.noticeText).put("firstWeekDate", settings.firstWeekDate), true)
    }

    fun listBlocked(): List<BlockedRule> {
        val arr = request("blocked.list", null, false) as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val weekArray = o.optJSONArray("weekLabels") ?: JSONArray()
            BlockedRule(
                id = o.optLong("id"), room = o.optString("room"),
                weekday = o.optString("weekday"), period = o.optString("period"),
                weekLabels = List(weekArray.length()) { weekArray.optString(it) },
            )
        }
    }

    fun createBlocked(rooms: List<String>, weekdays: List<String>, periods: List<String>, weeks: List<String>): Int {
        val res = obj(request("blocked.create", JSONObject()
            .put("rooms", JSONArray(rooms)).put("weekdays", JSONArray(weekdays))
            .put("periods", JSONArray(periods)).put("weekLabels", JSONArray(weeks)), true))
        return res.optInt("count")
    }

    fun deleteBlocked(id: Long) {
        request("blocked.delete", JSONObject().put("id", id), true)
    }

    fun clearBlocked() {
        request("blocked.clearAll", JSONObject(), true)
    }

    fun listSummary(): List<SummaryItem> {
        val arr = request("summary.list", null, false) as? JSONArray ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SummaryItem(
                teacherName = o.optString("teacherName"), courseName = o.optString("courseName"),
                classInfo = o.optString("classInfo"), weekRange = o.optString("weekRange"),
                headCount = o.optInt("headCount"), studentCount = o.optInt("studentCount"),
                hours = o.optInt("hours"), personHours = o.optInt("personHours"),
                phone = o.optString("phone"),
            )
        }
    }

    fun downloadBackup(): JSONObject = request("backup.download", null, false) as? JSONObject
        ?: throw ApiException("备份数据为空")

    fun restoreBackup(backup: JSONObject) {
        request("backup.restore", backup, true)
    }

    fun clearAllCourses() {
        request("admin.clearAllCourses", JSONObject(), true)
    }
}

/** 解析后端冲突错误：__CONFLICTS__[...]__END__\n描述 */
data class ConflictItem(
    val room: String, val weekday: String, val period: String, val weekLabel: String,
    val existingTeacher: String, val existingCourse: String, val existingClass: String,
)

fun parseConflicts(message: String): Pair<List<ConflictItem>, String> {
    val regex = Regex("^__CONFLICTS__(.*?)__END__\\n?([\\s\\S]*)$")
    val match = regex.find(message) ?: return emptyList<ConflictItem>() to message
    return try {
        val arr = JSONArray(match.groupValues[1])
        val list = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            ConflictItem(
                room = o.optString("room"), weekday = o.optString("weekday"),
                period = o.optString("period"), weekLabel = o.optString("weekLabel"),
                existingTeacher = o.optString("existingTeacher"),
                existingCourse = o.optString("existingCourse"),
                existingClass = o.optString("existingClass"),
            )
        }
        list to match.groupValues[2]
    } catch (e: Exception) {
        emptyList<ConflictItem>() to message
    }
}
