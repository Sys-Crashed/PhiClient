package org.dpdns.syscrashed.phiclient.gui.screen.category.profile;

import java.util.List;

import org.dpdns.syscrashed.phiclient.gui.component.PhiComponent;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSearchField;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiMetrics;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiTextWrap;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileError;
import org.lwjgl.input.Keyboard;

/**
 * The modal profile create/rename form
 * (package {@code org.dpdns.syscrashed.phiclient.gui.screen.category.profile}).
 *
 * <p>The dialog owns the name and description fields, keeps both fields unfocused when opened and
 * delegates creation or renaming to the category. The form is compact, centered and uses the same
 * parallelogram controls as the live Profile page.</p>
 */
public final class PhiProfileFormOverlay extends PhiComponent {

    /** Receives the profile-form actions. */
    public interface Listener {

        /**
         * @param name        entered profile name.
         * @param description entered description.
         */
        void onSave(String name, String description);

        /** Cancels the form without saving. */
        void onCancel();
    }

    private static final float PADDING = 16.0F;
    private static final float TITLE_SIZE = 17.0F;
    private static final float BODY_SIZE = 11.5F;
    private static final float LABEL_HEIGHT = 17.0F;
    private static final float FIELD_HEIGHT = 34.0F;
    private static final float ERROR_HEIGHT = 14.0F;
    private static final float BUTTON_HEIGHT = 28.0F;
    private static final float SAVE_WIDTH = 82.0F;
    private static final float CANCEL_WIDTH = 76.0F;

    private float uiScale = 1.0F;
    private final PhiSearchField nameField =
            new PhiSearchField(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    private final PhiSearchField descriptionField =
            new PhiSearchField(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    private final ProfileButton saveButton =
            new ProfileButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    "profile.action.save", ProfileButton.Style.PRIMARY);
    private final ProfileButton cancelButton =
            new ProfileButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F,
                    "profile.action.cancel", ProfileButton.Style.SECONDARY);

    private Listener listener;
    private PhiProfileError error;
    private boolean renameMode;
    private float fieldWidth;
    private float errorY;
    private float errorWidth;

    /** Creates an empty profile form overlay. */
    public PhiProfileFormOverlay() {
        super(0.0F, 0.0F, 0.0F, 0.0F);
        this.nameField.setShowIcon(false);
        this.descriptionField.setShowIcon(false);
        this.nameField.setChangeListener(new PhiSearchField.ChangeListener() {
            @Override
            public void onChanged(String text) {
                PhiProfileFormOverlay.this.error = null;
            }
        });
        this.descriptionField.setChangeListener(new PhiSearchField.ChangeListener() {
            @Override
            public void onChanged(String text) {
                PhiProfileFormOverlay.this.error = null;
            }
        });
        PhiSearchField.SubmitListener submit = new PhiSearchField.SubmitListener() {
            @Override
            public void onSubmit(String text) {
                PhiProfileFormOverlay.this.submit();
            }
        };
        this.nameField.setSubmitListener(submit);
        this.descriptionField.setSubmitListener(submit);
        this.saveButton.setListener(new ProfileButton.Listener() {
            @Override
            public void onClicked() {
                PhiProfileFormOverlay.this.submit();
            }
        });
        this.cancelButton.setListener(new ProfileButton.Listener() {
            @Override
            public void onClicked() {
                if (PhiProfileFormOverlay.this.listener != null) {
                    PhiProfileFormOverlay.this.listener.onCancel();
                }
            }
        });
    }

    /**
     * @param listener the action callback.
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Reconfigures the dialog for the current Hub geometry.
     *
     * @param x       left x of the dialog.
     * @param y       top y of the dialog.
     * @param width   dialog width.
     * @param height  dialog height.
     * @param uiScale design scale factor.
     */
    public void configure(float x, float y, float width, float height, float uiScale) {
        setX(x);
        setY(y);
        setWidth(width);
        setHeight(height);
        this.uiScale = uiScale;
    }

    /** Clears both fields and resets validation state before opening the create form. */
    public void showCreate() {
        this.renameMode = false;
        this.showFields("", "");
    }

    /**
     * Fills both fields before opening the rename form.
     *
     * @param name        current profile name.
     * @param description current profile description.
     */
    public void showRename(String name, String description) {
        this.renameMode = true;
        this.showFields(name, description);
    }

    private void showFields(String name, String description) {
        this.nameField.setText(name != null ? name : "");
        this.descriptionField.setText(description != null ? description : "");
        this.nameField.blur();
        this.descriptionField.blur();
        this.error = null;
    }

    /**
     * @param error the validation error to show below the fields, or {@code null} to clear it.
     */
    public void setError(PhiProfileError error) {
        this.error = error;
    }

    /** @return the entered profile name. */
    public String getNameText() {
        return this.nameField.getText();
    }

    /** @return the entered description. */
    public String getDescriptionText() {
        return this.descriptionField.getText();
    }

    private void submit() {
        this.nameField.blur();
        this.descriptionField.blur();
        if (this.listener != null) {
            this.listener.onSave(this.nameField.getText(), this.descriptionField.getText());
        }
    }

    @Override
    public void draw(NanoVGManager nvg, int mouseX, int mouseY, float partialTicks) {
        this.layout(nvg);
        float scale = this.uiScale;
        float padding = PADDING * scale;
        float radius = PhiMetrics.CORNER_RADIUS * scale;
        float titleSize = TITLE_SIZE * scale;
        float bodySize = BODY_SIZE * scale;
        float titleLineHeight = titleSize * 1.18F;
        float bodyLineHeight = bodySize * 1.30F;

        nvg.drawSkewRect(this.x, this.y, this.width, this.height, radius, PhiTheme.level2());

        float titleY = this.y + padding * 0.9F;
        String title = PhiI18n.get(this.renameMode
                ? "profile.rename.title" : "profile.create.title");
        String summary = PhiI18n.get(this.renameMode
                ? "profile.rename.summary" : "profile.create.summary");
        float textWidth = this.contentWidth(padding);
        FittedText.draw(nvg, title, this.leftAt(titleY, padding), titleY, textWidth,
                PhiTheme.textPrimary(), titleSize, Fonts.REGULAR);

        float summaryY = titleY + titleLineHeight + 3.0F * scale;
        List<String> summaryLines = PhiTextWrap.wrap(nvg, summary, bodySize, Fonts.REGULAR,
                textWidth);
        for (String line : summaryLines) {
            FittedText.draw(nvg, line, this.leftAt(summaryY, padding), summaryY, textWidth,
                    PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
            summaryY += bodyLineHeight;
        }

        float labelSize = bodySize;
        float nameLabelY = this.nameField.getY() - LABEL_HEIGHT * scale;
        float descriptionLabelY = this.descriptionField.getY() - LABEL_HEIGHT * scale;
        FittedText.draw(nvg, PhiI18n.get("profile.form.name"),
                this.leftAt(nameLabelY, padding), nameLabelY + (LABEL_HEIGHT * scale - labelSize) * 0.5F,
                textWidth, PhiTheme.textSecondary(), labelSize, Fonts.REGULAR);
        FittedText.draw(nvg, PhiI18n.get("profile.form.description"),
                this.leftAt(descriptionLabelY, padding),
                descriptionLabelY + (LABEL_HEIGHT * scale - labelSize) * 0.5F,
                textWidth, PhiTheme.textSecondary(), labelSize, Fonts.REGULAR);

        this.nameField.draw(nvg, mouseX, mouseY, partialTicks);
        this.descriptionField.draw(nvg, mouseX, mouseY, partialTicks);
        this.saveButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.cancelButton.draw(nvg, mouseX, mouseY, partialTicks);

        if (this.error != null) {
            float errorSize = 11.0F * scale;
            float errorOffset = Math.max(0.0F, (ERROR_HEIGHT * scale - errorSize) * 0.5F);
            FittedText.draw(nvg, PhiI18n.get(this.error.getKey()) + " !",
                    this.leftAt(this.errorY, padding), this.errorY + errorOffset,
                    this.errorWidth, PhiTheme.danger(), errorSize, Fonts.REGULAR);
        }
    }

    private void layout(NanoVGManager nvg) {
        float scale = this.uiScale;
        float padding = PADDING * scale;
        float titleSize = TITLE_SIZE * scale;
        float bodySize = BODY_SIZE * scale;
        float titleLineHeight = titleSize * 1.18F;
        float bodyLineHeight = bodySize * 1.30F;
        float textWidth = this.contentWidth(padding);

        float titleY = this.y + padding * 0.9F;
        List<String> summaryLines = PhiTextWrap.wrap(nvg, PhiI18n.get(this.renameMode
                        ? "profile.rename.summary" : "profile.create.summary"),
                bodySize, Fonts.REGULAR, textWidth);
        float summaryHeight = Math.max(bodyLineHeight, summaryLines.size() * bodyLineHeight);
        float formTop = titleY + titleLineHeight + 3.0F * scale
                + summaryHeight + 8.0F * scale;

        float labelHeight = LABEL_HEIGHT * scale;
        float fieldHeight = FIELD_HEIGHT * scale;
        float gap = 8.0F * scale;
        float nameLabelY = formTop;
        float nameFieldY = nameLabelY + labelHeight;
        float descriptionLabelY = nameFieldY + fieldHeight + gap;
        float descriptionFieldY = descriptionLabelY + labelHeight;
        this.errorY = descriptionFieldY + fieldHeight + 6.0F * scale;
        float buttonY = this.errorY + ERROR_HEIGHT * scale + 8.0F * scale;

        this.fieldWidth = Math.max(0.0F, this.width - padding * 2.0F);
        this.nameField.configure(
                PhiSkew.leftEdgeAt(this.x, this.y, this.height, nameFieldY + fieldHeight) + padding,
                nameFieldY, this.fieldWidth, fieldHeight, scale);
        this.descriptionField.configure(
                PhiSkew.leftEdgeAt(this.x, this.y, this.height,
                        descriptionFieldY + fieldHeight) + padding,
                descriptionFieldY, this.fieldWidth, fieldHeight, scale);
        this.nameField.setPlaceholder(PhiI18n.get("profile.form.name_hint"));
        this.descriptionField.setPlaceholder(PhiI18n.get("profile.form.description_hint"));

        float buttonHeight = BUTTON_HEIGHT * scale;
        float buttonGap = 8.0F * scale;
        float buttonRight = PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height,
                buttonY + buttonHeight) - padding;
        float saveWidth = SAVE_WIDTH * scale;
        float cancelWidth = CANCEL_WIDTH * scale;
        this.saveButton.configure(buttonRight - saveWidth, buttonY,
                saveWidth, buttonHeight, scale);
        this.cancelButton.configure(buttonRight - saveWidth - buttonGap - cancelWidth,
                buttonY, cancelWidth, buttonHeight, scale);

        float errorLeft = this.leftAt(this.errorY, padding);
        float errorRight = PhiSkew.rightEdgeAt(this.x, this.width, this.y, this.height,
                this.errorY + ERROR_HEIGHT * scale) - padding;
        this.errorWidth = Math.max(0.0F, errorRight - errorLeft);
    }

    private float contentWidth(float padding) {
        float left = PhiSkew.contentLeft(this.x, this.height, padding);
        float right = PhiSkew.contentRight(this.x, this.width, padding);
        return Math.max(0.0F, right - left);
    }

    private float leftAt(float y, float padding) {
        return PhiSkew.leftEdgeAt(this.x, this.y, this.height, y) + padding;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        if (!isInside(mouseX, mouseY)) {
            this.nameField.blur();
            this.descriptionField.blur();
            if (this.listener != null) {
                this.listener.onCancel();
            }
            return;
        }
        if (contains(this.nameField, mouseX, mouseY)) {
            this.descriptionField.blur();
            this.nameField.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (contains(this.descriptionField, mouseX, mouseY)) {
            this.nameField.blur();
            this.descriptionField.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        this.nameField.blur();
        this.descriptionField.blur();
        this.saveButton.mouseClicked(mouseX, mouseY, mouseButton);
        this.cancelButton.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.nameField.blur();
            this.descriptionField.blur();
            if (this.listener != null) {
                this.listener.onCancel();
            }
            return;
        }
        this.nameField.keyTyped(typedChar, keyCode);
        this.descriptionField.keyTyped(typedChar, keyCode);
    }

    private static boolean contains(PhiSearchField field, int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, field.getX(), field.getY(),
                field.getWidth(), field.getHeight());
    }
}
