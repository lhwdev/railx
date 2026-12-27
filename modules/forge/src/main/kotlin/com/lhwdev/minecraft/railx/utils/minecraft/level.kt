package com.lhwdev.minecraft.railx.utils.minecraft

import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.chunk.LevelChunk


fun LevelAccessor.dimension(): ResourceKey<Level> =
	(this as? Level)?.dimension() ?: Level.OVERWORLD

@Suppress("DEPRECATION")
fun LevelReader.getBlockEntityIfLoaded(pos: BlockPos): BlockEntity? {
	if(this !is LevelAccessor) {
		return if(hasChunkAt(pos)) getBlockEntity(pos) else null
	}
	
	if(isOutsideBuildHeight(pos)) return null
	
	val chunkSource = chunkSource
	val x = SectionPos.blockToSectionCoord(pos.x)
	val z = SectionPos.blockToSectionCoord(pos.z)
	return chunkSource.getChunkNow(x, z)
		?.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK)
}

fun LevelAccessor.isLoaded(pos: BlockPos): Boolean = when {
	this is Level -> isLoaded(pos)
	
	// copied from Level.isLoaded
	isOutsideBuildHeight(pos) -> false
	else -> chunkSource.hasChunk(
		SectionPos.blockToSectionCoord(pos.x),
		SectionPos.blockToSectionCoord(pos.z)
	)
}
