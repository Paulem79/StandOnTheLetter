package net.paulem.sotl.common.language;

public record Letter(BlockLanguage language, char character) {
    public boolean matches(BlockName block) {
        return language.initials(block).contains(character);
    }
}
