; Samaruc - plantilla de ensamblador para Sega Master System / Game Gear (Z80 / z88dk)
; Compila desde Samaruc con el perfil SMS (o Game Gear) o con:
;   zcc +sms -clib=default -o out/main src/main.asm -create-app
;
; z88dk aporta el arranque (vectores, pila, VDP) y llama a _main;
; no uses .org con esta plantilla.

SECTION code_user

PUBLIC _main

_main:
main_loop:
    halt                ; espera a la siguiente interrupcion de vblank
    jr main_loop
