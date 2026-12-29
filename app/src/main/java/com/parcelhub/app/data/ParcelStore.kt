package com.parcelhub.app.data

import android.content.Context
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.widget.WidgetUpdater

/**
 * 取件码记录仓库：所有读写都只落在一个 SharedPreferences 字符串里（Parcel.encode 格式）。
 * 任何增删改之后都会顺手刷新桌面小组件。
 */
object ParcelStore {

    fun load(context: Context): MutableList<Parcel> =
        Parcel.decode(Prefs.sp(context).getString(Prefs.KEY_PARCELS, null)).toMutableList()

    fun save(context: Context, list: List<Parcel>) {
        Prefs.sp(context).edit().putString(Prefs.KEY_PARCELS, Parcel.encode(list)).apply()
    }

    private fun nextId(list: List<Parcel>): Long = (list.maxOfOrNull { it.id } ?: 0L) + 1L

    /** 按添加顺序返回待取 / 已取列表（已取按取走时间倒序）。 */
    fun pending(context: Context): List<Parcel> = load(context).filter { !it.taken }

    fun picked(context: Context): List<Parcel> = load(context).filter { it.taken }.sortedByDescending { it.takenAt }

    /** 批量新增候选（例如一次截屏识别出多条），返回实际新增数量。 */
    fun addAll(context: Context, items: List<Parcel>, now: Long = System.currentTimeMillis()): Int {
        if (items.isEmpty()) return 0
        val list = load(context)
        var id = nextId(list)
        var added = 0
        for (item in items) {
            if (item.code.isBlank()) continue
            list.add(item.copy(id = id++, taken = false, createdAt = now, takenAt = 0L))
            added++
        }
        if (added > 0) {
            save(context, list)
            WidgetUpdater.refresh(context)
        }
        return added
    }

    fun add(context: Context, station: String, shortName: String, code: String, type: CaptureParser.Type, now: Long = System.currentTimeMillis(), locker: String = "", source: String = ""): Long {
        val list = load(context)
        val id = nextId(list)
        list.add(Parcel(id, station.trim(), shortName.trim(), code.trim(), type, false, now, 0L, locker.trim(), source.trim()))
        save(context, list)
        WidgetUpdater.refresh(context)
        return id
    }

    fun setTaken(context: Context, id: Long, taken: Boolean, now: Long = System.currentTimeMillis()) {
        val list = load(context)
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val p = list[idx]
        list[idx] = p.copy(taken = taken, takenAt = if (taken) now else 0L)
        save(context, list)
        WidgetUpdater.refresh(context)
    }

    /** 批量标记为已取 / 移回待取，返回实际改动的条数。 */
    fun setTakenMany(context: Context, ids: Collection<Long>, taken: Boolean, now: Long = System.currentTimeMillis()): Int {
        if (ids.isEmpty()) return 0
        val idSet = ids.toSet()
        val list = load(context)
        var changed = 0
        for (i in list.indices) {
            val p = list[i]
            if (p.id in idSet && p.taken != taken) {
                list[i] = p.copy(taken = taken, takenAt = if (taken) now else 0L)
                changed++
            }
        }
        if (changed > 0) {
            save(context, list)
            WidgetUpdater.refresh(context)
        }
        return changed
    }

    /** 批量删除，返回实际删除的条数。 */
    fun deleteMany(context: Context, ids: Collection<Long>): Int {
        if (ids.isEmpty()) return 0
        val idSet = ids.toSet()
        val list = load(context)
        val before = list.size
        list.removeAll { it.id in idSet }
        val removed = before - list.size
        if (removed > 0) {
            save(context, list)
            WidgetUpdater.refresh(context)
        }
        return removed
    }

    fun update(context: Context, parcel: Parcel) {
        val list = load(context)
        val idx = list.indexOfFirst { it.id == parcel.id }
        if (idx < 0) return
        list[idx] = parcel.copy(
            station = parcel.station.trim(),
            shortName = parcel.shortName.trim(),
            code = parcel.code.trim(),
            locker = parcel.locker.trim(),
            source = parcel.source.trim(),
        )
        save(context, list)
        WidgetUpdater.refresh(context)
    }

    /**
     * 删除一条记录；返回它原来在存储列表中的位置（没找到返回 -1）。
     * 滑动删除后的「撤回」用这个位置把记录原位插回。
     */
    fun delete(context: Context, id: Long): Int {
        val list = load(context)
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return -1
        list.removeAt(idx)
        save(context, list)
        WidgetUpdater.refresh(context)
        return idx
    }

    /**
     * 把一条记录快照原样写回：id 已存在则原位覆盖（撤回「标记已取 / 移回待取」），
     * 不存在则插回 [index] 位置（撤回删除；index 无效时放回末尾）。
     */
    fun restore(context: Context, parcel: Parcel, index: Int = -1) {
        val list = load(context)
        val idx = list.indexOfFirst { it.id == parcel.id }
        when {
            idx >= 0 -> list[idx] = parcel
            index in 0..list.size -> list.add(index, parcel)
            else -> list.add(parcel)
        }
        save(context, list)
        WidgetUpdater.refresh(context)
    }

    fun clearAll(context: Context) {
        save(context, emptyList())
        WidgetUpdater.refresh(context)
    }

    fun clearPicked(context: Context) {
        val list = load(context)
        if (list.removeAll { it.taken }) {
            save(context, list)
            WidgetUpdater.refresh(context)
        }
    }
}
