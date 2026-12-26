package com.example.ui.util

import com.example.data.model.FileEntryEntity
import com.example.data.model.SortField
import java.text.Collator
import java.util.Locale

object FileSortUtil {

    private val spanishCollator: Collator
        get() = Collator.getInstance(Locale("es", "ES")).apply {
            strength = Collator.PRIMARY
            decomposition = Collator.CANONICAL_DECOMPOSITION
        }

    /**
     * Compares two strings like Spanish localeCompare with `{ numeric: true, sensitivity: 'base' }`:
     * case- and accent-insensitive text chunks, numeric chunks compared by true integer value
     * without overflow (e.g. "archivo2" < "archivo10", "árbol" ≈ "arbol").
     */
    fun compareNamesEsNatural(a: String, b: String): Int {
        val collator = spanishCollator
        var i = 0
        var j = 0
        val lenA = a.length
        val lenB = b.length

        while (i < lenA && j < lenB) {
            val cA = a[i]
            val cB = b[j]
            val isDigitA = cA.isDigit()
            val isDigitB = cB.isDigit()

            if (isDigitA && isDigitB) {
                var endA = i
                while (endA < lenA && a[endA].isDigit()) endA++
                var endB = j
                while (endB < lenB && b[endB].isDigit()) endB++

                val numA = a.substring(i, endA).trimStart('0')
                val numB = b.substring(j, endB).trimStart('0')

                val lenCmp = numA.length.compareTo(numB.length)
                if (lenCmp != 0) return lenCmp

                val digitCmp = numA.compareTo(numB)
                if (digitCmp != 0) return digitCmp

                // Tie-break on leading zero count so order stays deterministic
                val rawLenCmp = (endA - i).compareTo(endB - j)
                if (rawLenCmp != 0) return rawLenCmp

                i = endA
                j = endB
            } else if (isDigitA != isDigitB) {
                return if (isDigitA) -1 else 1
            } else {
                var endA = i
                while (endA < lenA && !a[endA].isDigit()) endA++
                var endB = j
                while (endB < lenB && !b[endB].isDigit()) endB++

                val textCmp = collator.compare(a.substring(i, endA), b.substring(j, endB))
                if (textCmp != 0) return textCmp

                i = endA
                j = endB
            }
        }
        return (lenA - i).compareTo(lenB - j)
    }

    /**
     * Computes real recursive byte sizes for folders from the known file list (excluding Trash).
     */
    fun computeFolderSizeMap(allFiles: List<FileEntryEntity>): Map<String, Long> {
        val active = allFiles.filter { !it.inTrash }
        val byParent = active.groupBy { it.parentId }
        val cache = HashMap<String, Long>()

        fun sizeOf(folderId: String, visiting: MutableSet<String>): Long {
            cache[folderId]?.let { return it }
            if (!visiting.add(folderId)) return 0L
            var total = 0L
            byParent[folderId].orEmpty().forEach { child ->
                total += if (child.isFolder) {
                    sizeOf(child.id, visiting)
                } else {
                    child.sizeBytes.coerceAtLeast(0L)
                }
            }
            visiting.remove(folderId)
            cache[folderId] = total
            return total
        }

        active.filter { it.isFolder }.forEach { folder ->
            sizeOf(folder.id, HashSet())
        }
        return cache
    }

    /**
     * Default real ordering across Explorer and subfolders:
     * Folders first A-Z (Spanish natural order), then files by real modifiedAt descending (newest first).
     */
    fun sortExplorerDefault(items: List<FileEntryEntity>): List<FileEntryEntity> {
        val folders = items.filter { it.isFolder }
            .sortedWith { a, b -> compareNamesEsNatural(a.name, b.name) }
        val files = items.filter { !it.isFolder }
            .sortedWith { a, b ->
                val dateCmp = b.modifiedAt.compareTo(a.modifiedAt)
                if (dateCmp != 0) dateCmp else compareNamesEsNatural(a.name, b.name)
            }
        return folders + files
    }

    /**
     * Strictly real file ordering for "Archivos recientes":
     * numeric modifiedAt descending (newest first), tie-break by natural Spanish name.
     */
    fun sortRecentFilesNewestFirst(items: List<FileEntryEntity>): List<FileEntryEntity> {
        return items.sortedWith { a, b ->
            val dateCmp = b.modifiedAt.compareTo(a.modifiedAt)
            if (dateCmp != 0) dateCmp else compareNamesEsNatural(a.name, b.name)
        }
    }

    fun sortEntries(
        items: List<FileEntryEntity>,
        field: SortField,
        ascending: Boolean,
        folderSizes: Map<String, Long> = emptyMap()
    ): List<FileEntryEntity> {
        if (field == SortField.DEFAULT) {
            return sortExplorerDefault(items)
        }

        fun realSize(entry: FileEntryEntity): Long =
            if (entry.isFolder) folderSizes[entry.id] ?: entry.sizeBytes.coerceAtLeast(0L)
            else entry.sizeBytes.coerceAtLeast(0L)

        val comparator = Comparator<FileEntryEntity> { a, b ->
            val primary = when (field) {
                SortField.DEFAULT -> compareNamesEsNatural(a.name, b.name)
                SortField.NAME -> compareNamesEsNatural(a.name, b.name)
                SortField.DATE -> a.modifiedAt.compareTo(b.modifiedAt)
                SortField.SIZE -> realSize(a).compareTo(realSize(b))
                SortField.TYPE -> {
                    val catCmp = a.category.compareTo(b.category)
                    if (catCmp != 0) catCmp else {
                        val extA = a.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        val extB = b.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        extA.compareTo(extB)
                    }
                }
            }
            val directed = if (ascending) primary else -primary
            if (directed != 0) directed else compareNamesEsNatural(a.name, b.name)
        }

        val folders = items.filter { it.isFolder }.sortedWith(comparator)
        val files = items.filter { !it.isFolder }.sortedWith(comparator)
        return folders + files
    }
}
