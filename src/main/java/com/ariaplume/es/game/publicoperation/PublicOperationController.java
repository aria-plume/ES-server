package com.ariaplume.es.game.publicoperation;

import com.ariaplume.es.common.result.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import static com.ariaplume.es.game.publicoperation.PublicOperationDTO.*;

@RestController
@RequestMapping("/api/v1/games/{gameId}/public-operations")
public class PublicOperationController {
    private final GamePublicOperations operations;
    public PublicOperationController(GamePublicOperations operations){this.operations=operations;}
    @GetMapping public Result<Page> page(@PathVariable long gameId,@RequestParam(required=false) String cursor,@RequestParam(defaultValue="50") int limit,@RequestHeader(value="Authorization",required=false) String auth){return Result.success(operations.page(gameId,cursor,limit,auth));}
    @GetMapping("/snapshot") public Result<Snapshot> snapshot(@PathVariable long gameId,@RequestHeader(value="Authorization",required=false) String auth){return Result.success(operations.snapshot(gameId,auth));}
    @PostMapping("/preview/open") public Result<PreviewReceipt> open(@PathVariable long gameId,@Valid @RequestBody PreviewRequest request,@RequestHeader(value="Authorization",required=false) String auth){return Result.success(operations.open(gameId,request,auth));}
    @PostMapping("/preview/close") public Result<PreviewReceipt> close(@PathVariable long gameId,@Valid @RequestBody CloseRequest request,@RequestHeader(value="Authorization",required=false) String auth){return Result.success(operations.close(gameId,request,auth));}
}
