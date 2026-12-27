import type { MessageDescriptor } from "@lingui/core"
import { useLingui } from "@lingui/react"
import {
    ActionIcon,
    type ActionIconVariant,
    Box,
    Button,
    type ButtonVariant,
    Tooltip,
    useMantineTheme,
} from "@mantine/core"
import { forwardRef, type MouseEventHandler, type ReactNode } from "react"
import { Constants } from "@/app/constants"
import { useActionButton } from "@/hooks/useActionButton"

const shortcutEvents = { hover: true, focus: true, touch: false }

export type Mode = "auto" | "mobile" | "desktop"

interface ActionButtonProps {
    icon: ReactNode
    className?: string
    label?: string | MessageDescriptor
    onClick?: MouseEventHandler
    variant?: ActionIconVariant & ButtonVariant
    mode?: Mode
    href?: string
    shortcut?: string
}

/**
 * Switches between Button with label (desktop) and ActionIcon (mobile)
 */
export const ActionButton = forwardRef<HTMLDivElement, ActionButtonProps>((props: ActionButtonProps, ref) => {
    const { mobile } = useActionButton()
    const theme = useMantineTheme()
    const { _ } = useLingui()

    const label = typeof props.label === "string" ? props.label : props.label && _(props.label)
    const variant = props.variant ?? "subtle"

    const mode: Mode = props.mode ?? "auto"
    const iconOnly = mode === "mobile" || (mode === "auto" && mobile)
    const linkProps = props.href
        ? ({ component: "a", href: props.href, target: "_blank", rel: "noreferrer" } as const)
        : ({ component: "button" } as const)

    const actionProps = {
        ...linkProps,
        variant,
        className: props.className,
        onClick: props.onClick,
        "aria-label": label,
        "aria-keyshortcuts": props.shortcut,
    }
    const action = iconOnly ? (
        <ActionIcon {...actionProps} color={theme.primaryColor}>
            {props.icon}
        </ActionIcon>
    ) : (
        <Button {...actionProps} size="xs" leftSection={props.icon}>
            {label}
        </Button>
    )

    return (
        <Box ref={ref} className="cf-action-button">
            {iconOnly || props.shortcut ? (
                <Tooltip
                    label={
                        props.shortcut ? (
                            <>
                                {label} ({props.shortcut})
                            </>
                        ) : (
                            label
                        )
                    }
                    openDelay={Constants.tooltip.delay}
                    events={props.shortcut ? shortcutEvents : undefined}
                >
                    {action}
                </Tooltip>
            ) : (
                action
            )}
        </Box>
    )
})

ActionButton.displayName = "HeaderButton"
