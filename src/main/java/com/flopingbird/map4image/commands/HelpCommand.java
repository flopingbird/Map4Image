package com.flopingbird.map4image.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;

public class HelpCommand {
    public HelpCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("map4image").executes((command) ->
                help(command.getSource())));
        dispatcher.register(Commands.literal("map4image").then(Commands.literal("help").executes((command) ->
                help(command.getSource()))));
    }

    private int help(CommandSourceStack source) {
        Component helpMessage = formattedText("===========\n", ChatFormatting.RESET);
        helpMessage.getSiblings().add(formattedText("Image4Map Help\n", ChatFormatting.BOLD));
        helpMessage.getSiblings().add(formattedText("/map4image create '<link>' <dither type> <width> <height> <flip>\n", ChatFormatting.ITALIC));
        helpMessage.getSiblings().add(formattedText("    -The link MUST be surrouned by quotation marks\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    -For the dither type it is reccomended to select floydsteinberg\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    to see other dither types use /map4image dithers\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    -The height and width must be set at a whole number\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    one whole map is 128 pixels\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    -Flip is set to none if left unselected, this will flip the image\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    along a given direction (vertical/horizontal/both)\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("    Example that will generate a 4x4 supermap of an unflipped image:\n", ChatFormatting.UNDERLINE));
        helpMessage.getSiblings().add(formattedText("    /map4image create 'https://i.redd.it/6m9v8mu4pq5d1.jpg' floydsteinberg 512 512\n", ChatFormatting.RED));
        helpMessage.getSiblings().add(formattedText("    Important note regarding image link:\n", ChatFormatting.BOLD));
        helpMessage.getSiblings().add(formattedText("    The image link must end in a image file format (.jpg .png etc)\n", ChatFormatting.GRAY));
        helpMessage.getSiblings().add(formattedText("    to get this link in most browsers just right click the image\n", ChatFormatting.GRAY));
        helpMessage.getSiblings().add(formattedText("    and click copy image address. If the link is too long\n", ChatFormatting.GRAY));
        helpMessage.getSiblings().add(formattedText("    to input into the command use an image uploader\n", ChatFormatting.GRAY));
        helpMessage.getSiblings().add(formattedText("    such as Imgur to get a shorter link\n\n", ChatFormatting.GRAY));
        helpMessage.getSiblings().add(formattedText("/map4image help\n", ChatFormatting.ITALIC));
        helpMessage.getSiblings().add(formattedText("    This command\n\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("/map4image dithers\n", ChatFormatting.ITALIC));
        helpMessage.getSiblings().add(formattedText("    List dither algorithoms\n\n", ChatFormatting.RESET));
        helpMessage.getSiblings().add(formattedText("For more information regarding the mod visit\n", ChatFormatting.GREEN));
        helpMessage.getSiblings().add(Component.literal("https://modrinth.com/mod/map4image\n").withStyle(
                style -> style
                        .withColor(ChatFormatting.BLUE)
                        .withClickEvent(new ClickEvent.OpenUrl(
                                URI.create("https://modrinth.com/mod/map4image")
                        ))
        ));
        helpMessage.getSiblings().add(formattedText("===========", ChatFormatting.RESET));

        source.sendSystemMessage(helpMessage);
        return 1;
    }

    private static Component formattedText(String text, ChatFormatting c) { //this is so stupid
        return Component.literal(text).withStyle(c);
    }

}