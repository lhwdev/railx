package com.lhwdev.minecraft.railx.advancedRoller

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import kotlin.math.abs


class WideFillPlan(anchors: List<Anchor>, smooth: Boolean, depth: Int, canFill: (Target) -> Boolean) {
	data class Anchor(val pos: BlockPos, val height: Int)
	data class Target(val pos: BlockPos, val height: Int, val surface: Boolean, val depth: Int)
	
	private class Support(val anchorY: Int, val bottomY: Int, var topY: Int, val next: Support?)
	private class AnchorSurface(val y: Int, var height: Int, val next: AnchorSurface?)
	
	private class Column {
		var supports: Support? = null
		var anchorSurfaces: AnchorSurface? = null
		var surfaceY = Int.MIN_VALUE
		var surfaceHeight = 0
		var surfaceDepth = 0
		
		fun addSupport(anchorY: Int, bottomY: Int, topY: Int) {
			var support = supports
			while(support != null) {
				if(support.anchorY == anchorY) {
					support.topY = maxOf(support.topY, topY)
					return
				}
				support = support.next
			}
			supports = Support(anchorY, bottomY, topY, supports)
		}
		
		fun addSurface(y: Int, height: Int, depth: Int) {
			when {
				y > surfaceY || (y == surfaceY && height > surfaceHeight) -> {
					surfaceY = y
					surfaceHeight = height
					surfaceDepth = depth
				}
				
				y == surfaceY && height == surfaceHeight -> surfaceDepth = minOf(surfaceDepth, depth)
			}
		}
		
		fun targetAt(key: Long): Target? {
			val y = BlockPos.getY(key)
			var height = if(y == surfaceY) surfaceHeight else 0
			var minimumDepth = if(height > 0) surfaceDepth else Int.MAX_VALUE
			var anchorSurface = anchorSurfaces
			while(anchorSurface != null) {
				if(anchorSurface.y == y) {
					height = maxOf(height, anchorSurface.height)
					minimumDepth = 0
				}
				anchorSurface = anchorSurface.next
			}
			val isSurface = height > 0
			var hasSupport = false
			
			var support = supports
			while(support != null) {
				if(y in support.bottomY..support.topY) {
					minimumDepth = minOf(minimumDepth, support.anchorY - y)
					hasSupport = true
				}
				support = support.next
			}
			if(!hasSupport && !isSurface) return null
			
			if(hasSupport) height = 16
			return Target(BlockPos.of(key), height, surface = !hasSupport, depth = minimumDepth)
		}
		
		fun addAnchorSurface(y: Int, height: Int) {
			var surface = anchorSurfaces
			while(surface != null) {
				if(surface.y == y) {
					surface.height = maxOf(surface.height, height)
					return
				}
				surface = surface.next
			}
			anchorSurfaces = AnchorSurface(y, height, anchorSurfaces)
		}
	}
	
	
	val layers: List<List<Target>>
	
	init {
		val columns = Long2ObjectOpenHashMap<Column>()
		fun columnAt(x: Int, z: Int): Column {
			val key = BlockPos.asLong(x, 0, z)
			var column = columns[key]
			if(column == null) {
				column = Column()
				columns.put(key, column)
			}
			return column
		}
		
		if(depth >= 0) for((pos, height) in anchors) {
			val radius = if(smooth) (depth * 16 + height) / 2 else (depth + 1) / 2
			val limitedRadius = radius.coerceAtMost(10)
			
			for(dx in -limitedRadius..limitedRadius) {
				val remaining = limitedRadius - abs(dx)
				for(dz in -remaining..remaining) {
					val distance = abs(dx) + abs(dz)
					val firstDepth = if(smooth) {
						((2 * distance - height + 15) / 16).coerceAtLeast(0)
					} else {
						(2 * distance - 1).coerceAtLeast(0)
					}
					
					// Once a column enters an anchor's diamond, it remains included at every lower depth.
					val topY = pos.y - firstDepth
					val column = columnAt(pos.x + dx, pos.z + dz)
					column.addSupport(pos.y, bottomY = pos.y - depth, topY)
					if(smooth) {
						val surfaceHeight = (firstDepth * 16 + height - 2 * distance).coerceIn(0, 16)
						column.addSurface(topY + 1, surfaceHeight, firstDepth)
					}
				}
			}
			if(!smooth && height in 1..15) columnAt(pos.x, pos.z).addAnchorSurface(pos.y + 1, height)
		}
		
		val layers = List(size = (depth + 1).coerceAtLeast(0)) {
			ArrayList<Target>()
		}
		
		val visited = LongOpenHashSet()
		val queue = LongArrayFIFOQueue()
		
		fun visit(key: Long) {
			if(!visited.add(key)) return
			val columnKey = BlockPos.asLong(BlockPos.getX(key), 0, BlockPos.getZ(key))
			val column = columns[columnKey] ?: return
			val target = column.targetAt(key) ?: return
			if(!canFill(target)) return
			
			layers[target.depth].add(target)
			queue.enqueue(key)
		}
		
		for((pos, height) in anchors) {
			visit(pos.asLong())
			if(smooth || height in 1..15) visit(pos.above().asLong())
		}
		val directions = arrayOf(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN)
		while(!queue.isEmpty) {
			val key = queue.dequeueLong()
			for(direction in directions) visit(BlockPos.offset(key, direction))
		}
		this.layers = layers
	}
}
