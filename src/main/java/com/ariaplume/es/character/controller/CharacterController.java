package com.ariaplume.es.character.controller;

import com.ariaplume.es.character.service.CharacterQueryService;
import com.ariaplume.es.character.vo.CharacterConfigVO;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CharacterController {

    private final CharacterQueryService characterQueryService;

    public CharacterController(CharacterQueryService characterQueryService) {
        this.characterQueryService = characterQueryService;
    }

    @GetMapping("/api/v1/characters")
    public Result<List<CharacterConfigVO>> listCharacters() {
        return Result.success(characterQueryService.listEnabledCharacters());
    }
}
