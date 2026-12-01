# Praxis Arcana

## Setup

For setup instructions, please see the [Fabric Documentation page](https://docs.fabricmc.net/develop/getting-started/creating-a-project#setting-up) related to the IDE that you are using.

## License

Praxis Arcana is licensed under the [MIT License](LICENSE). Feel free to use, modify, and distribute it in your own projects and modpacks, provided that you include the original copyright and license notice.

## Animation
**assets**:
1. `"geo/folder/name.geo.json"`
2. `"animations/folder/name.animation.json"`
3. `"textures/folder/name.png"`
4. `"blockstates/name.json"` if it's block.
5. `"models/folder/name.json"`

`folder` can be `item` or `block` or something else... 

`blockstates/name.json`
```json
{
  "variants": {
    "": { "model": "mod_id:block/name" }
  }
}
```
`models/block/name.json`
```json
{
  "textures": { "particle": "mod_id:block/name" }
}
```
`models/item/name.json`
> Export model in blockbench as `Export AzureLib Display Settings`
```json
{
  "model": {
    "type": "minecraft:special",
    "base": "mod_id:item/name",
    "model": { "type": "azurelib:azurelib" }
  }
}
```

## Make BlockEntity class
```java
public class CustomBlockEntity extends BlockEntity {
    public CustomBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CUSTOM, pos, state);
    }
}
```
make sure about ModBlockEntities exists.
```java
public class CustomBlock extends BaseEntityBlock {
    // main code skipped
    
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
        // important when model has invisible layers
    }
    
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CustomBlockEntity be) {
            AzAnimHelper.playOnce(be, "interaction"); // take name from .animation.json file
        }
        return InteractionResult.SUCCESS;
    }
}
```
`ModBlocks.java`
```java
public static final Block CUSTOM_BLOCK = registerBlock(
            "custom_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.GUITAR)
                    .requiresCorrectToolForDrops()
                    .strength(6.0f, 9.0f)
                    .lightLevel(state -> 11)
                    .sound(SoundType.STONE)
                    .noOcclusion(), // Обязательно для 3D-моделей нестандартной формы!
            CustomBlock::new // Передаём props напрямую в ваш класс блока
    );
```
`ModBlockEntities.java`
```java
public static final BlockEntityType<CustomBlockEntity> CUSTOM = register(
        "custom",
        CustomBlockEntity::new,
        ModBlocks.CUSTOM_BLOCK
);
```

### Создание анимированной сущности (AzureLib 26.3)

1. **Ресурсы (Blockbench → Bedrock Geometry / Animation):**
    - Геометрия: `src/main/resources/assets/praxis_arcana/geo/entity/<name>.geo.json`
    - Анимации: `src/main/resources/assets/praxis_arcana/animations/entity/<name>.animation.json`
    - Текстура: `src/main/resources/assets/praxis_arcana/textures/entity/<name>.png`

2. **Регистрация сущности и атрибутов (`ModEntities`):**
    - Зарегистрировать `EntityType<T>` в `BuiltInRegistries.ENTITY_TYPE` через `ResourceKey`.
    - Для живых мобов (`LivingEntity` / `PathfinderMob`) обязательно зарегистрировать атрибуты через `FabricDefaultAttributeRegistry.register(TYPE, EntityClass.createAttributes())`.

3. **Диспетчер команд (`<Name>Dispatcher` + `MoveAnalysis`):**
    - Хранить статические `AzCommand` (разделяя `base_controller` для циклов `idle`/`walk` и `action_controller` для разовых жестов `PLAY_ONCE`).
    - Вызывать `moveAnalysis.update()` в `tick()`, но отправлять `AzCommand.sendForEntity(this)` **только при смене состояния** (идёт ↔ стоит), а не каждый тик — иначе таймер клипа постоянно сбрасывается в `0.0`.
    - Стартовый цикл покоя (`idle`) запускать один раз на клиенте при первом тике сущности.

4. **Клиентский аниматор (`<Name>Animator extends AzEntityAnimator<T>`):**
    - Зарегистрировать контроллеры в `registerControllers(...)` и вернуть путь к `.animation.json` в `getAnimationLocation(...)`.
    - При необходимости доворачивать кости (например, `"head"` по `yHeadRot - yBodyRot` и `xRot`) внутри `setCustomAnimations(...)`.

5. **Клиентский рендерер (`<Name>Renderer extends AzEntityRenderer<T>`):**
    - В конфигурации `AzEntityRendererConfig.builder(MODEL, TEXTURE)` **обязательно** передать `.setLodConfig(AzLodConfig.DISABLED)` и хук `.setPrerenderEntry(...)` с явным вызовом `animator.animate(entity, ctx.partialTick())`:
      ```java
      .setPrerenderEntry(ctx -> {
          MyEntity entity = ctx.animatable();
          AzAnimator<?, MyEntity> animator = AzAnimatorAccessor.getOrNull(entity);
          if (animator != null) {
              animator.animate(entity, ctx.partialTick());
          }
          return ctx;
      })
      ```
      *(Без `setPrerenderEntry` в сборке AzureLib 26.3 конвейер сущности создаёт аниматор, но пропускает вызов `setCustomAnimations` при рендере).*
    - Зарегистрировать рендерер в `PraxisArcanaClient.onInitializeClient()` через `EntityRendererRegistry.register(ModEntities.<NAME>, <Name>Renderer::new)`.
