package com.lhwdev.minecraft.railx.mixin.splitGraph;

import com.lhwdev.minecraft.railx.splitGraph.MovingTravellingPoint;
import com.lhwdev.minecraft.railx.splitGraph.SplitGraph;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.trains.entity.CarriageBogey;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackGraph;
import net.createmod.catnip.data.Couple;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(CarriageBogey.class)
public class CarriageBogeyMixin {
	@ModifyExpressionValue(method = "<init>(Lcom/simibubi/create/content/trains/bogey/AbstractBogeyBlock;" +
		"ZLnet/minecraft/nbt/CompoundTag;)V", at = @At(value = "NEW", target = "()Lcom/simibubi/create/content" +
		"/trains/entity/TravellingPoint;"))
	private static TravellingPoint travellingPointForCtor(TravellingPoint original) {
		return SplitGraph.getEnabled() && !(original instanceof MovingTravellingPoint)
			? new MovingTravellingPoint(original) : original;
	}
	
	@WrapOperation(method = "<init>(Lcom/simibubi/create/content/trains/bogey/AbstractBogeyBlock;" +
		"ZLnet/minecraft/nbt/CompoundTag;Lcom/simibubi/create/content/trains/entity/TravellingPoint;" +
		"Lcom/simibubi/create/content/trains/entity/TravellingPoint;)V", at = @At(value = "INVOKE", target = "Lnet" +
		"/createmod/catnip/data/Couple;create(Ljava/lang/Object;Ljava/lang/Object;)" +
		"Lnet/createmod/catnip/data/Couple;", ordinal = 0))
	Couple<TravellingPoint> mapTravellingPointsForCtor(
		Object point,
		Object point2,
		Operation<Couple<TravellingPoint>> original
	) {
		if(!SplitGraph.getEnabled()) return original.call(point, point2);
		MovingTravellingPoint p, p2;
		if(point instanceof MovingTravellingPoint split) p = split;
		else p = new MovingTravellingPoint((TravellingPoint) point);
		
		if(point2 instanceof MovingTravellingPoint split) p2 = split;
		else p2 = new MovingTravellingPoint((TravellingPoint) point2);
		
		return original.call(p, p2);
	}
	
	@WrapOperation(method = "lambda$read$4", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content" +
		"/trains" +
		"/entity/TravellingPoint;read(Lnet/minecraft/nbt/CompoundTag;" +
		"Lcom/simibubi/create/content/trains/graph/TrackGraph;" +
		"Lcom/simibubi/create/content/trains/graph/DimensionPalette;)" +
		"Lcom/simibubi/create/content/trains/entity/TravellingPoint;"))
	private static TravellingPoint readTravellingPoint(
		CompoundTag tag, TrackGraph graph,
		DimensionPalette dimensions,
		Operation<TravellingPoint> original
	) {
		if(!SplitGraph.getEnabled() && !tag.contains("railx:DestinationGraph"))
			return original.call(tag, graph, dimensions);
		return MovingTravellingPoint.read(tag, graph, dimensions, original::call);
	}
}
