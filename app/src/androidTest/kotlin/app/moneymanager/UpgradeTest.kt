package app.moneymanager

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moneymanager.data.AppDatabase
import app.moneymanager.data.Migrations
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpgradeTest {
    @Test
    fun recordsFromTheFirstVersionSurvive() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "upgrade-test.db"
        context.deleteDatabase(name)
        val schema = InstrumentationRegistry.getInstrumentation().context.assets.open("app.moneymanager.data.AppDatabase/1.json").bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("database")
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                e.optJSONArray("indices")?.let { list -> for (k in 0 until list.length()) db.execSQL(list.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table)) }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO people (id, name, archived) VALUES ('p1', 'Yacine', 0)")
            db.version = 1
        }
        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(*Migrations).build()
        runBlocking {
            assertEquals(listOf("Yacine"), upgraded.people().all().map { it.name })
            assertEquals(listOf<String?>(null), upgraded.people().all().map { it.avatar })
            assertEquals(0, upgraded.recurring().all().size)
        }
        upgraded.close()
        context.deleteDatabase(name)
    }
}
