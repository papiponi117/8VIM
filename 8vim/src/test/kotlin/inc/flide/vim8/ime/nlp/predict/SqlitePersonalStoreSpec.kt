package inc.flide.vim8.ime.nlp.predict

import android.content.Context
import io.kotest.core.spec.style.FunSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

class SqlitePersonalStoreSpec : FunSpec({
    test("clear learned data deletes the personal database files, and the old one") {
        val context = mockk<Context> { every { deleteDatabase(any()) } returns true }
        val model = PersonalModel(SqlitePersonalStore(context))

        model.clear()

        verify(exactly = 1) { context.deleteDatabase(SqlitePersonalStore.DB_NAME) }
        verify(exactly = 1) { context.deleteDatabase(SqlitePersonalStore.LEGACY_DB_NAME) }
    }
})
