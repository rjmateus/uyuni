# uyuni server action workflow
I was to develop a feature that will create a workflow to execute actions on a system or set of systems.

The idea is to create a new main menu item with "workflow" where user can manage those workflows.

# Workflow definition logic

The goal is to be able to define a list of steps. For each step it can define the action that should be executed, similar to what we have in the recurrent actions, were several salt states can be selected to be executed.
It should allow the execution of the high state or custom states.
it must have one difference for the recurrent actions, where reboot and reboot if needed must be independent from the other states.
We cannot mix in the smae workflow regular states and the reboot.

In each step, a system action must the schedule. Then after it finished, depending on its result it can schedule other actions (sucess or failure).

You can see a print screen of the possible actions at: UI_print.png

# scheduling

A workflow can be schedule for a single execution or it can be integrated in the existing recurrent actions.

It can be assigned at the system level, placing a new tab under system details "States" page. Same for system groups.

It can be assigned to recurrent actions at system, group and organization levels.