package com.homescapestool.app.engine

/** One staged write, shared by every feature planner (cards, clone, season). */
data class Op(
    val path: String,
    val value: Any?,
    val append: Boolean = false,
    val create: Boolean = false,
)

/** Apply a plan to a save, honouring append/create, and report failures. */
fun SaveGame.applyOps(ops: List<Op>): List<String> {
    val errors = ArrayList<String>()
    for (op in ops) {
        try {
            when {
                op.append -> append(op.path, op.value)
                op.create -> create(op.path, op.value)
                else -> setOrCreate(op.path, op.value)
            }
        } catch (e: Exception) {
            errors.add(e.message ?: "failed on ${op.path}")
        }
    }
    return errors
}
