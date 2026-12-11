package ru.dikora.app.data.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafetyRepositoryTest {
    private lateinit var context: Context
    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var repository: SafetyRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferences = context.getSharedPreferences(SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        repository = newRepository()
    }

    @After
    fun tearDown() {
        preferences.edit().clear().commit()
    }

    @Test
    fun duplicateChecklistGroupIsRejectedWithoutReplacingData() {
        val storage = SharedPreferencesSafetyStorage(context)
        val initial = (storage.load() as SafetyLoadResult.Success).snapshot
        assertTrue(storage.update { it.copy(checklists = it.checklists + it.checklists.first()) } is SafetyWriteResult.Failure)
        assertEquals(initial, (storage.load() as SafetyLoadResult.Success).snapshot)
        val plan = repository.savePlan(SafetyPlanDraft(title = "Поход", type = SafetyTripType.HIKE)).getOrThrow()
        val document = org.json.JSONObject(preferences.getString("safety_v1", "{}"))
        val groups = document.getJSONArray("checklists")
        groups.put(groups.getJSONObject(0))
        val damaged = document.toString()
        preferences.edit().putString("safety_v1", damaged).commit()
        assertTrue(storage.load() is SafetyLoadResult.Failure)
        assertTrue(repository.deletePlan(plan.id).isFailure)
        assertEquals(damaged, preferences.getString("safety_v1", null))
    }

    @Test
    fun createsAndEditsPlanKeepingIdAndOptionalFieldsOptional() {
        val created = repository.savePlan(SafetyPlanDraft(title = "Выход к озеру", type = SafetyTripType.FISHING)).getOrThrow()
        assertTrue(created.place.isEmpty())
        assertEquals(null, created.returnAt)
        assertTrue(created.participants.isEmpty())
        assertTrue(created.trustedContact.isEmpty())
        assertTrue(created.notes.isEmpty())

        val edited = repository.savePlan(SafetyPlanDraft(
            id = created.id, title = "Вечерняя рыбалка", type = SafetyTripType.FISHING,
            place = "Северный берег", returnAt = System.currentTimeMillis() + 5_000, participants = "Анна", notes = "Сверить погоду"
        )).getOrThrow()

        assertEquals(created.id, edited.id)
        assertEquals(created.createdAt, edited.createdAt)
        assertEquals("Вечерняя рыбалка", edited.title)
        assertEquals("Северный берег", edited.place)
        assertEquals("Анна", edited.participants)
    }

    @Test
    fun planAndPersonalDataSurviveRepositoryReopen() {
        val plan = repository.savePlan(SafetyPlanDraft(title = "Поход", type = SafetyTripType.HIKE, trustedContact = "Иван, +358000000")).getOrThrow()
        val reopened = newRepository().load() as SafetyLoadResult.Success

        assertEquals(plan.id, reopened.snapshot.plans.single().id)
        assertEquals("Иван, +358000000", reopened.snapshot.plans.single().trustedContact)
        assertEquals(defaultSafetyChecklists(), reopened.snapshot.checklists)
    }

    @Test
    fun controlTimeAndStatusesCanBeChanged() {
        val plan = repository.savePlan(SafetyPlanDraft(title = "Охота", type = SafetyTripType.HUNTING, returnAt = System.currentTimeMillis() + 60_000)).getOrThrow()
        val returned = repository.setPlanStatus(plan.id, SafetyPlanStatus.RETURNED).getOrThrow()
        assertEquals(SafetyPlanStatus.RETURNED, returned.status)
        val active = repository.setPlanStatus(plan.id, SafetyPlanStatus.ACTIVE).getOrThrow()
        assertEquals(SafetyPlanStatus.ACTIVE, active.status)
        val edited = repository.savePlan(SafetyPlanDraft(plan.id, plan.title, plan.type, returnAt = System.currentTimeMillis() + 120_000)).getOrThrow()
        assertNotEquals(plan.returnAt, edited.returnAt)
        val cancelled = repository.setPlanStatus(plan.id, SafetyPlanStatus.CANCELLED).getOrThrow()
        assertEquals(SafetyPlanStatus.CANCELLED, cancelled.status)
    }

    @Test
    fun contactsCanBeAddedEditedDialDataAndDeleted() {
        val added = repository.saveContact(name = "Доверенное лицо", phone = "+358 40 123", relationship = "Друг").getOrThrow()
        val edited = repository.saveContact(added.id, "Новый контакт", "+358 50 456", "Семья").getOrThrow()
        assertEquals(added.id, edited.id)
        assertEquals("Новый контакт", edited.name)
        assertEquals("+358 50 456", edited.phone)
        repository.deleteContact(edited.id).getOrThrow()
        assertTrue((repository.load() as SafetyLoadResult.Success).snapshot.contacts.isEmpty())
    }

    @Test
    fun checklistEditsAndCheckedStateSurviveReopenAndCanBeReset() {
        val first = (repository.load() as SafetyLoadResult.Success).snapshot.checklists.first()
        val item = first.items.first()
        repository.setChecklistChecked(first.kind, item.id, true).getOrThrow()
        val added = repository.addChecklistItem(first.kind, "Проверить рацию").getOrThrow()
        repository.updateChecklistItem(first.kind, added.id, "Проверить связь").getOrThrow()

        val reopened = (newRepository().load() as SafetyLoadResult.Success).snapshot.checklists.single { it.kind == first.kind }
        assertTrue(reopened.items.single { it.id == item.id }.checked)
        assertEquals("Проверить связь", reopened.items.single { it.id == added.id }.title)

        repository.restoreDefaultChecklists().getOrThrow()
        assertEquals(defaultSafetyChecklists(), (repository.load() as SafetyLoadResult.Success).snapshot.checklists)
    }

    @Test
    fun deletingPlanDoesNotAffectOtherPlans() {
        val first = repository.savePlan(SafetyPlanDraft(title = "Первый", type = SafetyTripType.FISHING)).getOrThrow()
        val second = repository.savePlan(SafetyPlanDraft(title = "Второй", type = SafetyTripType.HIKE)).getOrThrow()
        repository.deletePlan(first.id).getOrThrow()
        val remaining = (repository.load() as SafetyLoadResult.Success).snapshot.plans
        assertEquals(listOf(second.id), remaining.map { it.id })
    }

    @Test
    fun corruptedDataIsNotReplacedByEmptySnapshotAndWritesAreRejected() {
        val corrupted = "{not valid safety data"
        preferences.edit().putString("safety_v1", corrupted).commit()

        assertTrue(repository.load() is SafetyLoadResult.Failure)
        assertTrue(repository.savePlan(SafetyPlanDraft(title = "Новый план", type = SafetyTripType.HIKE)).isFailure)
        assertTrue(repository.saveContact(name = "Имя", phone = "123").isFailure)
        assertEquals(corrupted, preferences.getString("safety_v1", null))
        assertFalse(preferences.getString("safety_v1", null).isNullOrBlank())
    }

    @Test
    fun invalidEmptyRequiredValuesAreRejectedWithoutLosingStoredPlans() {
        val stored = repository.savePlan(SafetyPlanDraft(title = "Сохранённый", type = SafetyTripType.FISHING)).getOrThrow()
        assertTrue(repository.savePlan(SafetyPlanDraft(title = "   ", type = SafetyTripType.HIKE)).isFailure)
        val current = (repository.load() as SafetyLoadResult.Success).snapshot.plans
        assertEquals(listOf(stored.id), current.map { it.id })
    }

    @Test
    fun exhaustedPlanVersionCannotBeEditedOrReactivated() {
        val plan = repository.savePlan(SafetyPlanDraft(title = "Выезд", type = SafetyTripType.HIKE)).getOrThrow()
        val storage = SharedPreferencesSafetyStorage(context)
        val result = storage.update { snapshot ->
            snapshot.copy(plans = snapshot.plans.map { it.copy(updatedAt = Long.MAX_VALUE) })
        }
        assertTrue(result is SafetyWriteResult.Success)
        assertTrue(repository.savePlan(SafetyPlanDraft(plan.id, "Изменение", plan.type)).isFailure)
        assertTrue(repository.setPlanStatus(plan.id, SafetyPlanStatus.RETURNED).isFailure)
        val saved = (repository.load() as SafetyLoadResult.Success).snapshot.plans.single()
        assertEquals(plan.title, saved.title)
        assertEquals(SafetyPlanStatus.ACTIVE, saved.status)
        assertEquals(Long.MAX_VALUE, saved.updatedAt)
    }

    @Test
    fun ambiguousReferencesCannotDeleteOrModifyRecords() {
        val plan = SafetyPlan(id = "duplicate", title = "Выезд", type = SafetyTripType.HIKE)
        val contact = SafetyContact("contact", "Имя", "123")
        val item = SafetyChecklistItem(id = "item", title = "Проверка")
        val group = defaultSafetyChecklists().first().copy(items = listOf(item, item))
        var snapshot = SafetySnapshot(plans = listOf(plan, plan), contacts = listOf(contact, contact), checklists = listOf(group))
        val before = snapshot
        val fake = object : SafetyStorage {
            override fun load() = SafetyLoadResult.Success(snapshot)
            override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
                snapshot = transform(snapshot)
                return SafetyWriteResult.Success(snapshot)
            }
        }
        val repo = SafetyRepository(fake)
        assertTrue(repo.deletePlan(plan.id).isFailure)
        assertTrue(repo.deleteContact(contact.id).isFailure)
        assertTrue(repo.setChecklistChecked(group.kind, item.id, true).isFailure)
        assertTrue(repo.updateChecklistItem(group.kind, item.id, "Новое").isFailure)
        assertTrue(repo.deleteChecklistItem(group.kind, item.id).isFailure)
        assertEquals(before, snapshot)
    }

    private fun newRepository() = SafetyRepository(SharedPreferencesSafetyStorage(context))
}
