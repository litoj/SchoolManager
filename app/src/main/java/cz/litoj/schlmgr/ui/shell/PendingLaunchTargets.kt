package cz.litoj.schlmgr.ui.shell

/**
 * Import destinations waiting for publication, in launch order.
 * A new launch appends instead of replacing work still waiting for a screen.
 * Each mutation returns a new queue so Compose sees every delivery change.
 */
class PendingLaunchTargets(
	private val pending: List<MainLaunchTarget> = emptyList(),
) {

	fun add(target: MainLaunchTarget) = PendingLaunchTargets(pending + target)

	fun next(): MainLaunchTarget? = pending.firstOrNull()

	fun consume(target: MainLaunchTarget) = PendingLaunchTargets(pending.drop(1))

	fun isEmpty(): Boolean = pending.isEmpty()

	fun asList(): List<MainLaunchTarget> = pending.toList()
}
