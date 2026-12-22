package org.dpdns.syscrashed.phiclient.gui.screen.category;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.component.PhiConfirmOverlay;
import org.dpdns.syscrashed.phiclient.gui.component.PhiIconButton;
import org.dpdns.syscrashed.phiclient.gui.component.PhiSearchField;
import org.dpdns.syscrashed.phiclient.gui.icon.PhiIcons;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiHubLayout;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NanoVGManager;
import org.dpdns.syscrashed.phiclient.gui.nanovg.NvgScope;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Fonts;
import org.dpdns.syscrashed.phiclient.gui.screen.category.profile.PhiProfileCreateOverlay;
import org.dpdns.syscrashed.phiclient.gui.screen.category.profile.ProfileButton;
import org.dpdns.syscrashed.phiclient.gui.screen.category.profile.ProfileLayout;
import org.dpdns.syscrashed.phiclient.gui.screen.category.profile.ProfileRenderer;
import org.dpdns.syscrashed.phiclient.gui.theme.PhiTheme;
import org.dpdns.syscrashed.phiclient.gui.util.EntranceAnimation;
import org.dpdns.syscrashed.phiclient.gui.util.FittedText;
import org.dpdns.syscrashed.phiclient.gui.util.PhiOverlayMotion;
import org.dpdns.syscrashed.phiclient.gui.widget.PhiScrollState;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileApplicationResult;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDocument;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileError;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileException;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager.LibraryIssue;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileManager.ProfileStatus;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfileOperationResult;
import org.dpdns.syscrashed.phiclient.management.profile.PhiProfilePlan;
import org.dpdns.syscrashed.phiclient.platform.PhiProfileFileDialog;
import org.dpdns.syscrashed.phiclient.utils.animation.Direction;
import org.dpdns.syscrashed.phiclient.utils.animation.EaseOutCubic;
import org.lwjgl.input.Keyboard;

/**
 * The Profile category of the PhiHub (package
 * {@code org.dpdns.syscrashed.phiclient.gui.screen.category}).
 *
 * <p>The page hosts the local Profile library, create/rename forms, import validation, semantic
 * diff confirmation, result reports and the modal creation/deletion dialogs. All mutations are
 * delegated to {@link PhiProfileManager}; this class only owns page state and input routing.</p>
 */
public class ProfileCategory extends PhiCategory {

    private enum Page {
        LIST,
        RENAME,
        IMPORTING,
        CONFIRM_APPLY,
        RESULT
    }

    private enum DialogAction {
        NONE,
        CONFIRM_DELETE,
        NOTICE
    }

    private static final class RowActions {

        private final String profileId;
        private final ProfileButton apply;
        private final ProfileButton rename;
        private final ProfileButton export;
        private final ProfileButton delete;

        private RowActions(String profileId, ProfileButton apply, ProfileButton rename,
                           ProfileButton export, ProfileButton delete) {
            this.profileId = profileId;
            this.apply = apply;
            this.rename = rename;
            this.export = export;
            this.delete = delete;
        }
    }

    private static final class ViewSnapshot {

        private Page page;
        private String renameProfileId;
        private PhiProfilePlan pendingPlan;
        private PhiProfileError formError;
        private String formName;
        private String formDescription;
        private PhiProfileError resultError;
        private String resultTitleKey;
        private String resultMessageKey;
        private Object[] resultArgs;
        private boolean resultDanger;
    }

    private static final class FormGeometry {

        private float nameLabelY;
        private float nameFieldY;
        private float descriptionLabelY;
        private float descriptionFieldY;
        private float errorY;
        private float errorHeight;
        private float buttonY;
    }

    private static final int TRANSITION_MS = 338;
    private static final float DIALOG_ANIMATION_MS = 260.0F;
    private static final float DIALOG_REPLACEMENT_MS = 300.0F;

    private final PhiProfileManager manager;
    private final ProfileLayout geometry = new ProfileLayout();
    private final PhiSearchField nameField =
            new PhiSearchField(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    private final PhiSearchField descriptionField =
            new PhiSearchField(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
    private final PhiIconButton backButton =
            new PhiIconButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F, PhiIcons.BACK);
    private final PhiConfirmOverlay dialogOverlay;
    private final PhiConfirmOverlay outgoingDialogOverlay;
    private final PhiProfileCreateOverlay createOverlay = new PhiProfileCreateOverlay();

    private final ProfileButton createButton;
    private final ProfileButton importButton;
    private final ProfileButton formSaveButton;
    private final ProfileButton formCancelButton;
    private final ProfileButton applyConfirmButton;
    private final ProfileButton applyCancelButton;
    private final ProfileButton resultOkButton;
    private final ProfileButton importCancelButton;

    private final PhiScrollState listScroll = new PhiScrollState();
    private final PhiScrollState diffScroll = new PhiScrollState();
    private final EaseOutCubic transition = new EaseOutCubic(TRANSITION_MS, 1.0D);
    private final List<RowActions> rowActions = new ArrayList<RowActions>();
    private final Map<String, ProfileStatus> statuses =
            new LinkedHashMap<String, ProfileStatus>();

    private Page page = Page.LIST;
    private boolean transitionRunning;
    private ViewSnapshot outgoingState;
    private ViewSnapshot lastDrawnState;
    private String listSignature = "";
    private String renameProfileId;
    private String deleteProfileId;
    private PhiProfilePlan pendingPlan;
    private PhiProfileError formError;
    private PhiProfileError resultError;
    private String resultTitleKey;
    private String resultMessageKey;
    private Object[] resultArgs;
    private boolean resultDanger;
    private boolean scanRequested;
    private DialogAction dialogAction = DialogAction.NONE;
    private boolean dialogVisible;
    private float dialogVisibility;
    private boolean createDialogActive;
    private boolean dialogReplacement;
    private boolean replacementFromCreate;
    private long lastFrame = System.currentTimeMillis();
    private long lastStatusRefresh;

    /**
     * Creates the Profile category and wires page-local controls.
     */
    public ProfileCategory() {
        super("Profile", PhiIcons.FOLDER);
        this.manager = PhiClient.getInstance().getService(PhiProfileManager.class);
        this.dialogOverlay = new PhiConfirmOverlay(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
        this.outgoingDialogOverlay =
                new PhiConfirmOverlay(0.0F, 0.0F, 0.0F, 0.0F, 1.0F);

        this.nameField.setShowIcon(false);
        this.descriptionField.setShowIcon(false);
        this.nameField.setSubmitListener(new PhiSearchField.SubmitListener() {
            @Override
            public void onSubmit(String text) {
                ProfileCategory.this.saveForm();
            }
        });
        this.descriptionField.setSubmitListener(new PhiSearchField.SubmitListener() {
            @Override
            public void onSubmit(String text) {
                ProfileCategory.this.saveForm();
            }
        });
        this.backButton.setAction(new PhiIconButton.Action() {
            @Override
            public void onClicked() {
                ProfileCategory.this.navigateBack();
            }
        });
        this.dialogOverlay.setListener(new PhiConfirmOverlay.Listener() {
            @Override
            public void onConfirm() {
                ProfileCategory.this.confirmDialog();
            }

            @Override
            public void onCancel() {
                ProfileCategory.this.cancelDialog();
            }
        });
        this.createOverlay.setListener(new PhiProfileCreateOverlay.Listener() {
            @Override
            public void onSave(String name, String description) {
                ProfileCategory.this.saveCreate(name, description);
            }

            @Override
            public void onCancel() {
                ProfileCategory.this.cancelDialog();
            }
        });

        this.createButton = button("profile.action.create", ProfileButton.Style.PRIMARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.enterCreate();
                    }
                });
        this.importButton = button("profile.action.import", ProfileButton.Style.SECONDARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.chooseImport();
                    }
                });
        this.formSaveButton = button("profile.action.save", ProfileButton.Style.PRIMARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.saveForm();
                    }
                });
        this.formCancelButton = button("profile.action.cancel", ProfileButton.Style.SECONDARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.returnToList();
                    }
                });
        this.applyConfirmButton = button("profile.action.apply", ProfileButton.Style.PRIMARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.confirmApply();
                    }
                });
        this.applyCancelButton = button("profile.action.cancel", ProfileButton.Style.SECONDARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.returnToList();
                    }
                });
        this.resultOkButton = button("profile.action.ok", ProfileButton.Style.PRIMARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        ProfileCategory.this.returnToList();
                    }
                });
        this.importCancelButton = button("profile.action.cancel", ProfileButton.Style.SECONDARY,
                new ProfileButton.Listener() {
                    @Override
                    public void onClicked() {
                        if (ProfileCategory.this.manager != null) {
                            ProfileCategory.this.manager.cancelImport();
                        }
                        ProfileCategory.this.returnToList();
                    }
                });
    }

    private ProfileButton button(String key, ProfileButton.Style style,
                                 ProfileButton.Listener listener) {
        ProfileButton button = new ProfileButton(0.0F, 0.0F, 0.0F, 0.0F, 1.0F, key, style);
        button.setListener(listener);
        return button;
    }

    @Override
    public void layout(PhiHubLayout layout) {
        this.geometry.update(layout);
        this.configureBackButton();
        this.configurePageControls();
    }

    @Override
    public void draw(NanoVGManager nvg, PhiHubLayout layout, int mouseX, int mouseY,
                     float partialTicks) {
        if (this.manager == null) {
            return;
        }

        this.manager.pollBackground();
        this.consumeBackgroundOperation();

        if (this.page == Page.LIST && !this.scanRequested) {
            if (this.manager.isBusy()) {
                this.scanRequested = true;
            } else {
                this.scanRequested = this.manager.startLibraryRefresh();
            }
        }

        this.syncRowActions();
        this.refreshStatuses(false);
        this.configurePageControls();
        this.advance();

        if (this.transitionRunning && this.transition.isDone()) {
            this.transitionRunning = false;
            this.outgoingState = null;
        }

        ViewSnapshot current = this.captureSnapshot();
        if (this.transitionRunning && this.outgoingState != null) {
            this.drawTransition(nvg, layout, current, partialTicks);
        } else {
            this.drawPage(nvg, current, true, mouseX, mouseY, partialTicks);
        }
        this.lastDrawnState = this.captureSnapshot();
    }

    @Override
    public boolean hasModalOverlay() {
        return this.dialogVisible || this.dialogVisibility > 0.001F
                || this.dialogReplacement;
    }

    @Override
    public float getModalProgress() {
        return this.dialogReplacement ? 1.0F
                : EntranceAnimation.easeOutCubic(this.dialogVisibility);
    }

    @Override
    public void drawOverlayLayer(NanoVGManager nvg, int mouseX, int mouseY,
                                 float partialTicks) {
        if (!this.dialogVisible && this.dialogVisibility <= 0.001F) {
            return;
        }
        if (this.dialogReplacement) {
            float progress = Math.max(0.0F, Math.min(1.0F, this.dialogVisibility));
            float outgoingVisibility = 1.0F - progress;
            if (outgoingVisibility > 0.001F) {
                PhiOverlayMotion.drawReplacementExit(nvg,
                        this.replacementFromCreate
                                ? this.createOverlay : this.outgoingDialogOverlay,
                        outgoingVisibility, partialTicks, this.geometry.uiScale());
            }
            PhiOverlayMotion.drawReplacementEntrance(nvg, this.dialogOverlay, progress,
                    mouseX, mouseY, partialTicks, this.geometry.uiScale());
            return;
        }
        PhiOverlayMotion.draw(nvg, this.createDialogActive
                        ? this.createOverlay : this.dialogOverlay, this.dialogVisibility,
                mouseX, mouseY, partialTicks, this.geometry.uiScale());
    }

    private void drawPage(NanoVGManager nvg, ViewSnapshot state, boolean live,
                          int mouseX, int mouseY, float partialTicks) {
        String titleKey;
        String descriptionKey;
        boolean subpage = state.page != Page.LIST;
        if (state.page == Page.LIST) {
            titleKey = "category.profile.title";
            descriptionKey = "profile.home.summary";
        } else if (state.page == Page.RENAME) {
            titleKey = "profile.rename.title";
            descriptionKey = "profile.rename.summary";
        } else if (state.page == Page.IMPORTING) {
            titleKey = "profile.import.title";
            descriptionKey = "profile.import.summary";
        } else if (state.page == Page.CONFIRM_APPLY) {
            titleKey = "profile.apply.title";
            descriptionKey = "profile.apply.summary";
        } else {
            titleKey = state.resultError == null
                    ? "profile.result.title_success" : "profile.result.title_failed";
            descriptionKey = "profile.result.summary";
        }

        ProfileRenderer.drawHeader(nvg, this.geometry, titleKey, descriptionKey, subpage,
                this.backButton, live ? mouseX : -1, live ? mouseY : -1, partialTicks);

        if (state.page == Page.LIST) {
            this.drawListPage(nvg, mouseX, mouseY, partialTicks);
        } else if (state.page == Page.RENAME) {
            if (live) {
                this.drawFormPage(nvg, mouseX, mouseY, partialTicks);
            } else {
                this.drawFormSnapshot(nvg, state, partialTicks);
            }
        } else if (state.page == Page.IMPORTING) {
            this.drawImportingPage(nvg, mouseX, mouseY, partialTicks);
        } else if (state.page == Page.CONFIRM_APPLY) {
            this.drawApplyPage(nvg, state.pendingPlan, mouseX, mouseY, partialTicks);
        } else {
            this.drawResultPage(nvg, state, mouseX, mouseY, partialTicks);
        }
    }

    private void drawTransition(NanoVGManager nvg, PhiHubLayout layout, ViewSnapshot incoming,
                                float partialTicks) {
        float padding = layout.getPadding();
        float contentTop = layout.getHubY() + padding;
        float contentBottom = layout.getHubY() + layout.getHubHeight() - padding;
        float contentHeight = Math.max(0.0F, contentBottom - contentTop);
        float contentLeft = layout.getBandInnerEdgeXAt(contentTop) + padding;
        float contentRight = layout.getRightEdgeXAt(contentTop) - padding;
        float contentWidth = Math.max(0.0F, contentRight - contentLeft);
        if (contentHeight <= 0.0F || contentWidth <= 0.0F) {
            this.drawPage(nvg, incoming, true, -1, -1, partialTicks);
            return;
        }

        float progress = this.transition.getValueFloat();
        nvg.save();
        NvgScope.skewTo(nvg, contentLeft, contentTop);
        nvg.intersectScissor(0.0F, 0.0F, contentWidth, contentHeight);
        NvgScope.unskewFrom(nvg, contentLeft, contentTop);
        if (this.transition.getDirection() == Direction.BACKWARDS) {
            drawTransitionPage(nvg, this, incoming,
                    -contentWidth * progress, 1.0F, partialTicks);
            drawTransitionPage(nvg, this, this.outgoingState,
                    contentWidth * (1.0F - progress), progress, partialTicks);
        } else {
            drawTransitionPage(nvg, this, this.outgoingState,
                    -contentWidth * progress, 1.0F - progress, partialTicks);
            drawTransitionPage(nvg, this, incoming,
                    contentWidth * (1.0F - progress), 1.0F, partialTicks);
        }
        nvg.restore();
    }

    private static void drawTransitionPage(NanoVGManager nvg, ProfileCategory category,
                                           ViewSnapshot state, float offsetX,
                                           float alpha, float partialTicks) {
        nvg.save();
        nvg.translate(offsetX, 0.0F);
        nvg.setGlobalAlpha(alpha);
        category.drawPage(nvg, state, false, -1, -1, partialTicks);
        nvg.resetGlobalAlpha();
        nvg.restore();
    }

    private void drawListPage(NanoVGManager nvg, int mouseX, int mouseY,
                              float partialTicks) {
        boolean busy = this.manager.isBusy();
        this.createButton.setEnabled(!busy);
        this.importButton.setEnabled(!busy);
        this.createButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.importButton.draw(nvg, mouseX, mouseY, partialTicks);

        List<PhiProfileDocument> profiles = this.manager.profiles();
        List<LibraryIssue> issues = this.manager.libraryIssues();
        float listTop = this.geometry.listY();
        float listHeight = this.geometry.listHeight();
        float rowStride = this.geometry.rowHeight() + this.geometry.rowGap();
        float issueStride = this.geometry.issueHeight() + this.geometry.rowGap();
        float contentHeight = profiles.isEmpty() ? 0.0F
                : profiles.size() * rowStride - this.geometry.rowGap();
        if (!issues.isEmpty()) {
            contentHeight += (profiles.isEmpty() ? 0.0F : this.geometry.rowGap())
                    + issues.size() * issueStride - this.geometry.rowGap();
        }
        this.listScroll.setContentSize(contentHeight, listHeight);

        if (profiles.isEmpty() && issues.isEmpty()) {
            float cardHeight = Math.min(84.0F * this.geometry.uiScale(),
                    Math.max(40.0F * this.geometry.uiScale(), listHeight));
            float cardTop = ProfileRenderer.centeredTop(listTop, listHeight, cardHeight);
            ProfileRenderer.drawMessageCard(nvg, this.geometry, cardTop, cardHeight,
                    PhiI18n.get(busy ? "profile.loading" : "profile.empty.title"),
                    PhiI18n.get(busy ? "profile.loading"
                            : "profile.empty.description"), false);
            return;
        }

        float listX = this.geometry.listX();
        NvgScope.pushSkewed(nvg, listX, listTop);
        nvg.intersectScissor(0.0F, 0.0F, this.geometry.usableWidth(), listHeight);
        NvgScope.popSkewed(nvg, listX, listTop);

        float offset = this.listScroll.getOffset();
        for (int index = 0; index < profiles.size(); index++) {
            float rowY = listTop + index * rowStride - offset;
            if (rowY + this.geometry.rowHeight() < listTop
                    || rowY > listTop + listHeight) {
                continue;
            }
            PhiProfileDocument document = profiles.get(index);
            float rowX = this.geometry.rowXAt(rowY);
            float actionX = this.geometry.rowActionX(rowX, 0);
            float textRight = Math.max(this.geometry.rowContentLeft(rowX),
                    actionX - 10.0F * this.geometry.uiScale());
            ProfileStatus status = this.statuses.get(
                    document.getManifest().getProfileId());
            ProfileRenderer.drawProfileRow(nvg, this.geometry, document,
                    status != null ? status : ProfileStatus.NONE,
                    rowX, rowY, textRight, mouseX, mouseY);

            if (index < this.rowActions.size()) {
                this.configureRowButtons(this.rowActions.get(index), rowX, rowY);
                RowActions actions = this.rowActions.get(index);
                actions.apply.draw(nvg, mouseX, mouseY, partialTicks);
                actions.rename.draw(nvg, mouseX, mouseY, partialTicks);
                actions.export.draw(nvg, mouseX, mouseY, partialTicks);
                actions.delete.draw(nvg, mouseX, mouseY, partialTicks);
            }
        }

        float issueStart = listTop + profiles.size() * rowStride
                + (profiles.isEmpty() ? 0.0F : this.geometry.rowGap()) - offset;
        for (int index = 0; index < issues.size(); index++) {
            float rowY = issueStart + index * issueStride;
            if (rowY + this.geometry.issueHeight() < listTop
                    || rowY > listTop + listHeight) {
                continue;
            }
            LibraryIssue issue = issues.get(index);
            ProfileRenderer.drawIssueRow(nvg, this.geometry, issue.getFileName(),
                    issue.getError().getKey(), this.geometry.rowXAt(rowY), rowY);
        }

        NvgScope.pop(nvg);
    }

    private void drawFormPage(NanoVGManager nvg, int mouseX, int mouseY,
                              float partialTicks) {
        float scale = this.geometry.uiScale();
        FormGeometry form = this.formGeometry();
        float fieldHeight = this.geometry.formFieldHeight();
        float fieldWidth = this.geometry.usableWidth();

        this.nameField.setPlaceholder(PhiI18n.get("profile.form.name_hint"));
        this.descriptionField.setPlaceholder(PhiI18n.get("profile.form.description_hint"));
        float nameFieldX = this.geometry.contentLeftAt(form.nameFieldY + fieldHeight);
        float descriptionFieldX =
                this.geometry.contentLeftAt(form.descriptionFieldY + fieldHeight);
        this.nameField.configure(nameFieldX, form.nameFieldY, fieldWidth, fieldHeight, scale);
        this.descriptionField.configure(descriptionFieldX, form.descriptionFieldY,
                fieldWidth, fieldHeight, scale);

        float labelHeight = this.geometry.formLabelHeight();
        float bodySize = 11.5F * scale;
        float labelOffset = Math.max(0.0F, (labelHeight - bodySize) * 0.5F);
        float nameTextX = this.geometry.contentLeftAt(form.nameLabelY);
        FittedText.draw(nvg, PhiI18n.get("profile.form.name"), nameTextX,
                form.nameLabelY + labelOffset,
                fieldWidth, PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);
        float descriptionTextX = this.geometry.contentLeftAt(form.descriptionLabelY);
        FittedText.draw(nvg, PhiI18n.get("profile.form.description"), descriptionTextX,
                form.descriptionLabelY + labelOffset, fieldWidth, PhiTheme.textSecondary(),
                bodySize,
                Fonts.REGULAR);

        this.nameField.draw(nvg, mouseX, mouseY, partialTicks);
        this.descriptionField.draw(nvg, mouseX, mouseY, partialTicks);
        this.formSaveButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.formCancelButton.draw(nvg, mouseX, mouseY, partialTicks);

        if (this.formError != null) {
            float errorSize = 11.0F * scale;
            float errorOffset = Math.max(0.0F, (form.errorHeight - errorSize) * 0.5F);
            FittedText.draw(nvg, PhiI18n.get(this.formError.getKey()) + " !",
                    this.geometry.contentLeftAt(form.errorY), form.errorY + errorOffset,
                    this.geometry.usableWidth(), PhiTheme.danger(), errorSize,
                    Fonts.REGULAR);
        }
    }

    private void drawFormSnapshot(NanoVGManager nvg, ViewSnapshot state,
                                  float partialTicks) {
        float scale = this.geometry.uiScale();
        FormGeometry form = this.formGeometry();
        float fieldHeight = this.geometry.formFieldHeight();
        float fieldWidth = this.geometry.usableWidth();
        float labelHeight = this.geometry.formLabelHeight();
        float bodySize = 11.5F * scale;
        float labelOffset = Math.max(0.0F, (labelHeight - bodySize) * 0.5F);

        String nameLabel = PhiI18n.get("profile.form.name");
        String descriptionLabel = PhiI18n.get("profile.form.description");
        FittedText.draw(nvg, nameLabel, this.geometry.contentLeftAt(form.nameLabelY),
                form.nameLabelY + labelOffset, fieldWidth, PhiTheme.textSecondary(),
                bodySize, Fonts.REGULAR);
        FittedText.draw(nvg, descriptionLabel,
                this.geometry.contentLeftAt(form.descriptionLabelY),
                form.descriptionLabelY + labelOffset, fieldWidth,
                PhiTheme.textSecondary(), bodySize, Fonts.REGULAR);

        float nameX = this.geometry.contentLeftAt(form.nameFieldY + fieldHeight);
        float descriptionX =
                this.geometry.contentLeftAt(form.descriptionFieldY + fieldHeight);
        ProfileRenderer.drawStaticField(nvg, this.geometry, nameX, form.nameFieldY,
                fieldWidth, fieldHeight, state.formName,
                PhiI18n.get("profile.form.name_hint"));
        ProfileRenderer.drawStaticField(nvg, this.geometry, descriptionX,
                form.descriptionFieldY, fieldWidth, fieldHeight, state.formDescription,
                PhiI18n.get("profile.form.description_hint"));

        this.formSaveButton.draw(nvg, -1, -1, partialTicks);
        this.formCancelButton.draw(nvg, -1, -1, partialTicks);
        if (state.formError != null) {
            float errorSize = 11.0F * scale;
            float errorOffset = Math.max(0.0F, (form.errorHeight - errorSize) * 0.5F);
            FittedText.draw(nvg, PhiI18n.get(state.formError.getKey()) + " !",
                    this.geometry.contentLeftAt(form.errorY), form.errorY + errorOffset,
                    fieldWidth, PhiTheme.danger(), errorSize, Fonts.REGULAR);
        }
    }

    private FormGeometry formGeometry() {
        float scale = this.geometry.uiScale();
        float labelHeight = this.geometry.formLabelHeight();
        float fieldHeight = this.geometry.formFieldHeight();
        float gap = 10.0F * scale;
        float errorHeight = 14.0F * scale;
        float buttonGap = 10.0F * scale;
        float buttonHeight = 28.0F * scale;
        float totalHeight = labelHeight + fieldHeight + gap + labelHeight + fieldHeight
                + gap + errorHeight + buttonGap + buttonHeight;
        float availableTop = this.geometry.bodyTop();
        float availableBottom = this.geometry.contentBottom();
        float top = ProfileRenderer.centeredTop(availableTop,
                availableBottom - availableTop, totalHeight);

        FormGeometry form = new FormGeometry();
        form.nameLabelY = top;
        form.nameFieldY = form.nameLabelY + labelHeight;
        form.descriptionLabelY = form.nameFieldY + fieldHeight + gap;
        form.descriptionFieldY = form.descriptionLabelY + labelHeight;
        form.errorY = form.descriptionFieldY + fieldHeight + gap;
        form.errorHeight = errorHeight;
        form.buttonY = form.errorY + form.errorHeight + buttonGap;
        return form;
    }

    private void drawImportingPage(NanoVGManager nvg, int mouseX, int mouseY,
                                   float partialTicks) {
        float height = this.centeredCardHeight(80.0F * this.geometry.uiScale());
        float top = this.centeredCardTop(height);
        ProfileRenderer.drawMessageCard(nvg, this.geometry, top, height,
                PhiI18n.get("profile.import.validating"),
                PhiI18n.get("profile.import.validating.desc"), false);
        this.importCancelButton.draw(nvg, mouseX, mouseY, partialTicks);
    }

    private void drawApplyPage(NanoVGManager nvg, PhiProfilePlan plan, int mouseX, int mouseY,
                               float partialTicks) {
        if (plan == null) {
            return;
        }
        float scale = this.geometry.uiScale();
        float top = this.geometry.bodyTop();
        String summary = PhiI18n.tr("profile.diff.summary",
                Integer.valueOf(plan.getDiff().getEntries().size()),
                Integer.valueOf(plan.getIgnored().size()),
                Integer.valueOf(plan.getPreserved().size()),
                Integer.valueOf(countDefaults(plan)));
        float summarySize = 11.0F * scale;
        float summaryHeight = 16.0F * scale;
        FittedText.draw(nvg, summary, this.geometry.contentLeftAt(top),
                top + (summaryHeight - summarySize) * 0.5F,
                this.geometry.usableWidth(), PhiTheme.textSecondary(),
                summarySize, Fonts.REGULAR);

        float diffTop = top + summaryHeight + 4.0F * scale;
        float buttonsY = this.geometry.contentBottom()
                - this.getApplyButtonHeight();
        float diffHeight = Math.max(0.0F,
                buttonsY - 8.0F * scale - diffTop);
        float rowStride = this.geometry.diffRowHeight() + this.geometry.diffRowGap();
        List<org.dpdns.syscrashed.phiclient.management.profile.PhiProfileDiff.Entry> entries =
                plan.getDiff().getEntries();
        this.diffScroll.setContentSize(
                entries.isEmpty() ? 0.0F : entries.size() * rowStride
                        - this.geometry.diffRowGap(), diffHeight);

        if (entries.isEmpty()) {
            float cardHeight = Math.min(68.0F * scale, diffHeight);
            float cardTop = ProfileRenderer.centeredTop(diffTop, diffHeight, cardHeight);
            ProfileRenderer.drawMessageCard(nvg, this.geometry, cardTop, cardHeight,
                    PhiI18n.get("profile.apply.no_changes"),
                    PhiI18n.get("profile.apply.no_changes_desc"), false);
        } else {
            float diffX = this.geometry.contentLeftAt(diffTop);
            NvgScope.pushSkewed(nvg, diffX, diffTop);
            nvg.intersectScissor(0.0F, 0.0F, this.geometry.usableWidth(), diffHeight);
            NvgScope.popSkewed(nvg, diffX, diffTop);
            float offset = this.diffScroll.getOffset();
            for (int index = 0; index < entries.size(); index++) {
                float rowY = diffTop + index * rowStride - offset;
                if (rowY + this.geometry.diffRowHeight() < diffTop
                        || rowY > diffTop + diffHeight) {
                    continue;
                }
                float rowX = this.geometry.contentLeftAt(rowY + this.geometry.diffRowHeight())
                        - PhiSkew.offset(this.geometry.diffRowHeight());
                ProfileRenderer.drawDiffRow(nvg, this.geometry, entries.get(index),
                        rowX, rowY);
            }
            NvgScope.pop(nvg);
        }

        this.applyConfirmButton.draw(nvg, mouseX, mouseY, partialTicks);
        this.applyCancelButton.draw(nvg, mouseX, mouseY, partialTicks);
    }

    private void drawResultPage(NanoVGManager nvg, ViewSnapshot state, int mouseX, int mouseY,
                                float partialTicks) {
        String message;
        boolean danger = state.resultDanger;
        if (state.resultError != null) {
            message = PhiI18n.get(state.resultError.getKey()) + " !";
            danger = true;
        } else if (state.resultMessageKey != null) {
            message = state.resultArgs != null && state.resultArgs.length > 0
                    ? PhiI18n.tr(state.resultMessageKey, state.resultArgs)
                    : PhiI18n.get(state.resultMessageKey);
        } else {
            message = "";
        }
        float height = this.centeredCardHeight(90.0F * this.geometry.uiScale());
        float top = this.centeredCardTop(height);
        String title = PhiI18n.get(state.resultTitleKey != null
                ? state.resultTitleKey : "profile.action.ok");
        ProfileRenderer.drawMessageCard(nvg, this.geometry, top, height, title, message,
                danger);
        this.resultOkButton.draw(nvg, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.manager == null) {
            return;
        }
        if (this.hasModalOverlay()) {
            if (this.dialogVisible) {
                if (this.createDialogActive) {
                    this.createOverlay.mouseClicked(mouseX, mouseY, mouseButton);
                } else {
                    this.dialogOverlay.mouseClicked(mouseX, mouseY, mouseButton);
                }
            }
            return;
        }
        if (this.transitionRunning) {
            return;
        }
        if (mouseButton == 1 && this.page != Page.LIST) {
            this.navigateBack();
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        if (this.page != Page.LIST && this.insideBackButton(mouseX, mouseY)) {
            this.backButton.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }

        if (this.page == Page.LIST) {
            this.mouseClickedList(mouseX, mouseY);
        } else if (this.page == Page.RENAME) {
            this.mouseClickedForm(mouseX, mouseY);
        } else if (this.page == Page.IMPORTING) {
            this.importCancelButton.mouseClicked(mouseX, mouseY, mouseButton);
        } else if (this.page == Page.CONFIRM_APPLY) {
            this.applyConfirmButton.mouseClicked(mouseX, mouseY, mouseButton);
            this.applyCancelButton.mouseClicked(mouseX, mouseY, mouseButton);
        } else {
            this.resultOkButton.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    private void mouseClickedList(int mouseX, int mouseY) {
        if (this.manager.isBusy()) {
            return;
        }
        this.createButton.mouseClicked(mouseX, mouseY, 0);
        this.importButton.mouseClicked(mouseX, mouseY, 0);
        if (!this.insideList(mouseX, mouseY)) {
            return;
        }

        float listTop = this.geometry.listY();
        float listBottom = listTop + this.geometry.listHeight();
        float stride = this.geometry.rowHeight() + this.geometry.rowGap();
        float offset = this.listScroll.getOffset();
        for (int index = 0; index < this.rowActions.size(); index++) {
            float rowY = listTop + index * stride - offset;
            if (rowY + this.geometry.rowHeight() < listTop || rowY > listBottom) {
                continue;
            }
            RowActions actions = this.rowActions.get(index);
            actions.apply.mouseClicked(mouseX, mouseY, 0);
            actions.rename.mouseClicked(mouseX, mouseY, 0);
            actions.export.mouseClicked(mouseX, mouseY, 0);
            actions.delete.mouseClicked(mouseX, mouseY, 0);
        }
    }

    private void mouseClickedForm(int mouseX, int mouseY) {
        boolean nameInside = this.containsField(this.nameField, mouseX, mouseY);
        boolean descriptionInside = this.containsField(this.descriptionField, mouseX, mouseY);
        if (nameInside) {
            this.descriptionField.blur();
            this.nameField.mouseClicked(mouseX, mouseY, 0);
            return;
        }
        if (descriptionInside) {
            this.nameField.blur();
            this.descriptionField.mouseClicked(mouseX, mouseY, 0);
            return;
        }
        this.nameField.blur();
        this.descriptionField.blur();
        this.formSaveButton.mouseClicked(mouseX, mouseY, 0);
        this.formCancelButton.mouseClicked(mouseX, mouseY, 0);
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (this.hasModalOverlay()) {
            if (this.dialogVisible) {
                if (this.createDialogActive) {
                    this.createOverlay.keyTyped(typedChar, keyCode);
                } else {
                    this.dialogOverlay.keyTyped(typedChar, keyCode);
                }
            }
            return;
        }
        if (this.transitionRunning) {
            return;
        }
        if (this.page == Page.RENAME) {
            this.nameField.keyTyped(typedChar, keyCode);
            this.descriptionField.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public boolean handleBack() {
        if (this.hasModalOverlay()) {
            if (this.dialogVisible) {
                if (this.createDialogActive) {
                    this.createOverlay.keyTyped('\0', Keyboard.KEY_ESCAPE);
                } else {
                    this.dialogOverlay.keyTyped('\0', Keyboard.KEY_ESCAPE);
                }
            }
            return true;
        }
        if (this.transitionRunning) {
            return true;
        }
        if (this.page == Page.RENAME) {
            if (this.nameField.isFocused()) {
                this.nameField.keyTyped('\0', Keyboard.KEY_ESCAPE);
                return true;
            }
            if (this.descriptionField.isFocused()) {
                this.descriptionField.keyTyped('\0', Keyboard.KEY_ESCAPE);
                return true;
            }
        }
        if (this.page != Page.LIST) {
            this.returnToList();
            return true;
        }
        return false;
    }

    @Override
    public void onPageHidden() {
        if (this.page == Page.IMPORTING && this.manager != null) {
            this.manager.cancelImport();
        }
        closeDialogImmediately();
        this.nameField.blur();
        this.descriptionField.blur();
        this.page = Page.LIST;
        this.transitionRunning = false;
        this.outgoingState = null;
        this.lastDrawnState = null;
        this.pendingPlan = null;
        this.renameProfileId = null;
        this.deleteProfileId = null;
        this.formError = null;
        this.resultError = null;
        this.scanRequested = false;
        this.configurePageControls();
    }

    @Override
    public boolean onWheel(float notches, int mouseX, int mouseY) {
        if (this.hasModalOverlay() || this.transitionRunning) {
            return false;
        }
        if (this.page == Page.LIST && this.insideList(mouseX, mouseY)) {
            this.listScroll.wheelStep(notches
                    * (this.geometry.rowHeight() + this.geometry.rowGap()));
            return true;
        }
        if (this.page == Page.CONFIRM_APPLY && this.pendingPlan != null) {
            float scale = this.geometry.uiScale();
            float top = this.geometry.bodyTop() + 20.0F * scale;
            float buttonsY = this.geometry.contentBottom() - this.getApplyButtonHeight();
            float diffHeight = Math.max(0.0F, buttonsY - 8.0F * scale - top);
            float diffX = this.geometry.contentLeftAt(top);
            if (PhiSkew.contains(mouseX, mouseY, diffX - PhiSkew.offset(diffHeight),
                    top, this.geometry.usableWidth(), diffHeight)) {
                this.diffScroll.wheelStep(notches
                        * (this.geometry.diffRowHeight() + this.geometry.diffRowGap()));
                return true;
            }
        }
        return false;
    }

    private void consumeBackgroundOperation() {
        if (this.page != Page.IMPORTING || this.manager.isBusy()) {
            return;
        }
        PhiProfilePlan plan = this.manager.takeImportPlan();
        PhiProfileError error = this.manager.takeImportError();
        if (plan != null) {
            this.pendingPlan = plan;
            this.diffScroll.reset();
            this.changePage(Page.CONFIRM_APPLY);
            this.configurePageControls();
        } else if (error != null) {
            this.showFailure(error);
        } else {
            this.showFailure(PhiProfileError.INVALID_FORMAT);
        }
    }

    private void enterCreate() {
        if (this.hasModalOverlay()) {
            return;
        }
        this.renameProfileId = null;
        this.formError = null;
        this.createOverlay.show();
        this.createDialogActive = true;
        this.dialogAction = DialogAction.NONE;
        this.dialogVisibility = 0.0F;
        this.dialogVisible = true;
        this.dialogReplacement = false;
        this.replacementFromCreate = false;
        this.configurePageControls();
    }

    private void chooseImport() {
        File selected = PhiProfileFileDialog.openProfile(
                PhiI18n.get("profile.import.dialog"));
        if (selected == null) {
            return;
        }
        PhiProfileOperationResult started = this.manager.startImport(selected);
        if (!started.isSuccess()) {
            this.showFailure(started.getError());
            return;
        }
        this.changePage(Page.IMPORTING);
        this.configurePageControls();
    }

    private void saveForm() {
        PhiProfileOperationResult result = this.manager.renameProfile(this.renameProfileId,
                this.nameField.getText(), this.descriptionField.getText());

        if (result.isSuccess()) {
            this.refreshStatuses(true);
            this.showSuccess("profile.result.renamed_title",
                    "profile.result.renamed", null);
            return;
        }
        PhiProfileError error = result.getError();
        if (error == PhiProfileError.INVALID_NAME
                || error == PhiProfileError.INVALID_DESCRIPTION
                || error == PhiProfileError.DUPLICATE_NAME) {
            this.formError = error;
        } else {
            this.showFailure(error);
        }
    }

    private void saveCreate(String name, String description) {
        PhiProfileOperationResult result = this.manager.createProfile(name, description);
        if (result.isSuccess()) {
            this.refreshStatuses(true);
            this.showDialogNotice("profile.result.created_title",
                    "profile.result.created", null);
            return;
        }
        this.createOverlay.setError(result.getError() != null
                ? result.getError() : PhiProfileError.INVALID_FORMAT);
    }

    private void openApply(String profileId) {
        try {
            this.pendingPlan = this.manager.prepareApply(profileId);
            this.diffScroll.reset();
            this.changePage(Page.CONFIRM_APPLY);
            this.configurePageControls();
        } catch (PhiProfileException exception) {
            this.showFailure(exception.getError());
        }
    }

    private void openRename(String profileId) {
        PhiProfileDocument document = this.manager.findProfile(profileId);
        if (document == null) {
            this.showFailure(PhiProfileError.NOT_FOUND);
            return;
        }
        this.renameProfileId = profileId;
        this.nameField.setText(document.getManifest().getName());
        this.descriptionField.setText(document.getManifest().getDescription());
        this.formError = null;
        this.changePage(Page.RENAME);
        this.configurePageControls();
        this.nameField.focus();
    }

    private void export(String profileId) {
        PhiProfileDocument document = this.manager.findProfile(profileId);
        if (document == null) {
            this.showFailure(PhiProfileError.NOT_FOUND);
            return;
        }
        File target = PhiProfileFileDialog.saveProfile(
                PhiI18n.get("profile.export.dialog"),
                PhiProfileFileDialog.suggestedFileName(document.getManifest().getName()));
        if (target == null) {
            return;
        }
        if (!target.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".phiprofile")) {
            target = new File(target.getParentFile(),
                    target.getName() + ".phiprofile");
        }
        PhiProfileOperationResult result = this.manager.exportProfile(profileId, target);
        if (result.isSuccess()) {
            this.showSuccess("profile.result.exported_title", "profile.result.exported", null);
        } else {
            this.showFailure(result.getError());
        }
    }

    private void openDelete(String profileId) {
        PhiProfileDocument document = this.manager.findProfile(profileId);
        if (document == null) {
            this.showFailure(PhiProfileError.NOT_FOUND);
            return;
        }
        this.deleteProfileId = profileId;
        this.dialogOverlay.show(
                PhiI18n.tr("profile.delete.card_title",
                        document.getManifest().getName()),
                PhiI18n.get("profile.delete.message"),
                PhiI18n.get("profile.action.delete"),
                PhiI18n.get("profile.action.cancel"),
                true);
        this.dialogAction = DialogAction.CONFIRM_DELETE;
        this.createDialogActive = false;
        this.dialogVisibility = 0.0F;
        this.dialogVisible = true;
        this.dialogReplacement = false;
        this.replacementFromCreate = false;
    }

    private void confirmApply() {
        if (this.pendingPlan == null) {
            return;
        }
        PhiProfilePlan plan = this.pendingPlan;
        this.pendingPlan = null;
        PhiProfileApplicationResult result = this.manager.apply(plan);
        if (result.isSuccess()) {
            this.refreshStatuses(true);
            this.showSuccess("profile.result.applied_title", "profile.result.applied",
                    new Object[] {
                            Integer.valueOf(result.getAppliedCount()),
                            Integer.valueOf(result.getIgnoredCount()),
                            Integer.valueOf(result.getPreservedCount()),
                            Integer.valueOf(result.getDefaultedCount())
                    });
        } else {
            this.showFailure(result.isRollbackFailed()
                    ? PhiProfileError.ROLLBACK_FAILED : result.getError());
        }
    }

    private void showSuccess(String titleKey, String messageKey, Object[] args) {
        this.resultError = null;
        this.resultDanger = false;
        this.resultTitleKey = titleKey;
        this.resultMessageKey = messageKey;
        this.resultArgs = args;
        this.changePage(Page.RESULT);
        this.configurePageControls();
    }

    private void showDialogNotice(String titleKey, String messageKey, Object[] args) {
        String title = PhiI18n.get(titleKey);
        String message = messageKey == null ? ""
                : args != null && args.length > 0
                ? PhiI18n.tr(messageKey, args) : PhiI18n.get(messageKey);
        if (this.dialogVisible || this.dialogVisibility > 0.001F) {
            boolean fromCreate = this.createDialogActive;
            if (!fromCreate) {
                this.outgoingDialogOverlay.copyContentFrom(this.dialogOverlay);
            }
            this.dialogOverlay.showNotice(title, message, PhiI18n.get("profile.action.ok"));
            this.dialogAction = DialogAction.NOTICE;
            this.createDialogActive = false;
            this.dialogVisibility = 0.0F;
            this.dialogVisible = true;
            this.dialogReplacement = true;
            this.replacementFromCreate = fromCreate;
            return;
        }
        openDialogNotice(title, message);
    }

    private void openDialogNotice(String title, String message) {
        this.dialogOverlay.showNotice(title, message, PhiI18n.get("profile.action.ok"));
        this.dialogAction = DialogAction.NOTICE;
        this.createDialogActive = false;
        this.dialogVisibility = 0.0F;
        this.dialogVisible = true;
        this.dialogReplacement = false;
        this.replacementFromCreate = false;
    }

    private void confirmDialog() {
        if (!this.dialogVisible) {
            return;
        }
        if (this.dialogAction == DialogAction.CONFIRM_DELETE) {
            String profileId = this.deleteProfileId;
            this.deleteProfileId = null;
            PhiProfileOperationResult result = this.manager.deleteProfile(profileId);
            if (result.isSuccess()) {
                this.refreshStatuses(true);
                this.showDialogNotice("profile.result.deleted_title",
                        "profile.result.deleted", null);
            } else {
                this.closeDialogImmediately();
                this.showFailure(result.getError());
            }
            return;
        }
        this.closeDialog();
    }

    private void cancelDialog() {
        this.closeDialog();
    }

    private void closeDialog() {
        this.dialogVisible = false;
        this.dialogAction = DialogAction.NONE;
        this.dialogReplacement = false;
        this.replacementFromCreate = false;
        this.deleteProfileId = null;
    }

    private void closeDialogImmediately() {
        this.dialogVisible = false;
        this.dialogVisibility = 0.0F;
        this.dialogAction = DialogAction.NONE;
        this.createDialogActive = false;
        this.dialogReplacement = false;
        this.replacementFromCreate = false;
        this.deleteProfileId = null;
    }

    private void showFailure(PhiProfileError error) {
        this.resultError = error != null ? error : PhiProfileError.INVALID_FORMAT;
        this.resultDanger = true;
        this.resultTitleKey = "profile.result.title_failed";
        this.resultMessageKey = null;
        this.resultArgs = null;
        this.changePage(Page.RESULT);
        this.configurePageControls();
    }

    private void navigateBack() {
        if (this.page == Page.LIST) {
            return;
        }
        this.returnToList();
    }

    private void returnToList() {
        this.closeDialogImmediately();
        if (this.page == Page.IMPORTING && this.manager != null) {
            this.manager.cancelImport();
        }
        this.nameField.blur();
        this.descriptionField.blur();
        this.changePage(Page.LIST, true);
        this.renameProfileId = null;
        this.deleteProfileId = null;
        this.pendingPlan = null;
        this.formError = null;
        this.resultError = null;
        this.resultMessageKey = null;
        this.resultArgs = null;
        this.configurePageControls();
        this.refreshStatuses(true);
    }

    private void changePage(Page next) {
        this.changePage(next, false);
    }

    private void changePage(Page next, boolean backwards) {
        if (this.page == next) {
            return;
        }
        if (this.lastDrawnState != null) {
            this.outgoingState = this.lastDrawnState;
            this.transition.setDirection(backwards ? Direction.BACKWARDS : Direction.FORWARDS);
            this.transition.reset();
            this.transitionRunning = true;
        } else {
            this.outgoingState = null;
            this.transitionRunning = false;
        }
        this.page = next;
    }

    private ViewSnapshot captureSnapshot() {
        ViewSnapshot snapshot = new ViewSnapshot();
        snapshot.page = this.page;
        snapshot.renameProfileId = this.renameProfileId;
        snapshot.pendingPlan = this.pendingPlan;
        snapshot.formError = this.formError;
        snapshot.formName = this.nameField.getText();
        snapshot.formDescription = this.descriptionField.getText();
        snapshot.resultError = this.resultError;
        snapshot.resultTitleKey = this.resultTitleKey;
        snapshot.resultMessageKey = this.resultMessageKey;
        snapshot.resultArgs = this.resultArgs;
        snapshot.resultDanger = this.resultDanger;
        return snapshot;
    }

    private void configurePageControls() {
        if (this.geometry.uiScale() <= 0.0F) {
            return;
        }
        float scale = this.geometry.uiScale();
        float buttonHeight = 28.0F * scale;
        float gap = 8.0F * scale;
        this.dialogOverlay.configure(this.geometry.dialogX(), this.geometry.dialogY(),
                this.geometry.dialogWidth(), this.geometry.dialogHeight(), scale);
        this.outgoingDialogOverlay.configure(this.geometry.dialogX(), this.geometry.dialogY(),
                this.geometry.dialogWidth(), this.geometry.dialogHeight(), scale);
        this.createOverlay.configure(this.geometry.createDialogX(),
                this.geometry.createDialogY(), this.geometry.createDialogWidth(),
                this.geometry.createDialogHeight(), scale);

        if (this.page == Page.LIST) {
            float y = this.geometry.actionY();
            float height = this.geometry.actionHeight();
            float importWidth = 92.0F * scale;
            float createWidth = 122.0F * scale;
            float right = this.geometry.contentRightAt(y + height);
            this.importButton.configure(right - importWidth, y, importWidth, height, scale);
            this.createButton.configure(right - importWidth - gap - createWidth, y,
                    createWidth, height, scale);
        } else if (this.page == Page.RENAME) {
            FormGeometry form = this.formGeometry();
            float fieldHeight = this.geometry.formFieldHeight();
            float fieldWidth = this.geometry.usableWidth();
            this.nameField.configure(
                    this.geometry.contentLeftAt(form.nameFieldY + fieldHeight),
                    form.nameFieldY, fieldWidth, fieldHeight, scale);
            this.descriptionField.configure(
                    this.geometry.contentLeftAt(form.descriptionFieldY + fieldHeight),
                    form.descriptionFieldY, fieldWidth, fieldHeight, scale);
            float buttonY = form.buttonY;
            float right = this.geometry.contentRightAt(buttonY + buttonHeight);
            float saveWidth = 82.0F * scale;
            float cancelWidth = 76.0F * scale;
            this.formSaveButton.configure(right - saveWidth, buttonY, saveWidth,
                    buttonHeight, scale);
            this.formCancelButton.configure(right - saveWidth - gap - cancelWidth,
                    buttonY, cancelWidth, buttonHeight, scale);
        } else {
            float buttonY = this.geometry.contentBottom() - buttonHeight;
            float right = this.geometry.contentRightAt(buttonY + buttonHeight);
            float firstWidth = 86.0F * scale;
            float secondWidth = 76.0F * scale;
            if (this.page == Page.IMPORTING) {
                this.importCancelButton.configure(right - secondWidth, buttonY,
                        secondWidth, buttonHeight, scale);
            } else if (this.page == Page.CONFIRM_APPLY) {
                this.applyConfirmButton.configure(right - firstWidth, buttonY,
                        firstWidth, buttonHeight, scale);
                this.applyCancelButton.configure(
                        right - firstWidth - gap - secondWidth, buttonY,
                        secondWidth, buttonHeight, scale);
            } else {
                float okWidth = 72.0F * scale;
                this.resultOkButton.configure(right - okWidth, buttonY, okWidth,
                        buttonHeight, scale);
            }
        }
    }

    private void configureBackButton() {
        float size = this.geometry.backButtonSize();
        this.backButton.setX(this.geometry.backButtonX());
        this.backButton.setY(this.geometry.backButtonY());
        this.backButton.setWidth(size);
        this.backButton.setHeight(size);
    }

    private void syncRowActions() {
        StringBuilder signature = new StringBuilder();
        List<PhiProfileDocument> profiles = this.manager.profiles();
        for (PhiProfileDocument profile : profiles) {
            signature.append(profile.getManifest().getProfileId()).append('|');
        }
        String current = signature.toString();
        if (current.equals(this.listSignature)) {
            return;
        }
        this.listSignature = current;
        this.rowActions.clear();
        for (PhiProfileDocument profile : profiles) {
            final String profileId = profile.getManifest().getProfileId();
            RowActions actions = new RowActions(profileId,
                    button("profile.action.apply", ProfileButton.Style.PRIMARY,
                            new ProfileButton.Listener() {
                                @Override
                                public void onClicked() {
                                    ProfileCategory.this.openApply(profileId);
                                }
                            }),
                    button("profile.action.rename", ProfileButton.Style.SECONDARY,
                            new ProfileButton.Listener() {
                                @Override
                                public void onClicked() {
                                    ProfileCategory.this.openRename(profileId);
                                }
                            }),
                    button("profile.action.export", ProfileButton.Style.SECONDARY,
                            new ProfileButton.Listener() {
                                @Override
                                public void onClicked() {
                                    ProfileCategory.this.export(profileId);
                                }
                            }),
                    button("profile.action.delete", ProfileButton.Style.DANGER,
                            new ProfileButton.Listener() {
                                @Override
                                public void onClicked() {
                                    ProfileCategory.this.openDelete(profileId);
                                }
                            }));
            this.rowActions.add(actions);
        }
        this.refreshStatuses(true);
    }

    private void configureRowButtons(RowActions actions, float rowX, float rowY) {
        float scale = this.geometry.uiScale();
        float height = this.geometry.rowActionHeight();
        float y = rowY + (this.geometry.rowHeight() - height) * 0.5F;
        actions.apply.configure(this.geometry.rowActionX(rowX, 0), y,
                this.geometry.rowActionWidth(0), height, scale);
        actions.rename.configure(this.geometry.rowActionX(rowX, 1), y,
                this.geometry.rowActionWidth(1), height, scale);
        actions.export.configure(this.geometry.rowActionX(rowX, 2), y,
                this.geometry.rowActionWidth(2), height, scale);
        actions.delete.configure(this.geometry.rowActionX(rowX, 3), y,
                this.geometry.rowActionWidth(3), height, scale);
    }

    private void refreshStatuses(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - this.lastStatusRefresh < 500L) {
            return;
        }
        this.lastStatusRefresh = now;
        this.statuses.clear();
        for (PhiProfileDocument profile : this.manager.profiles()) {
            String id = profile.getManifest().getProfileId();
            this.statuses.put(id, this.manager.statusOf(id));
        }
    }

    private void advance() {
        long now = System.currentTimeMillis();
        float delta = Math.min(100.0F, now - this.lastFrame);
        this.lastFrame = now;
        this.listScroll.update(delta);
        this.diffScroll.update(delta);
        float dialogDuration = this.dialogReplacement
                ? DIALOG_REPLACEMENT_MS : DIALOG_ANIMATION_MS;
        this.dialogVisibility = this.dialogVisible
                ? Math.min(1.0F, this.dialogVisibility + delta / dialogDuration)
                : Math.max(0.0F, this.dialogVisibility - delta / dialogDuration);
        if (this.dialogReplacement && this.dialogVisible && this.dialogVisibility >= 1.0F) {
            this.dialogVisibility = 1.0F;
            this.dialogReplacement = false;
            this.replacementFromCreate = false;
        }
        if (!this.dialogVisible && this.dialogVisibility <= 0.001F) {
            this.createDialogActive = false;
            this.dialogReplacement = false;
            this.replacementFromCreate = false;
        }
    }

    private boolean insideList(int mouseX, int mouseY) {
        float height = this.geometry.listHeight();
        if (height <= 0.0F) {
            return false;
        }
        return PhiSkew.contains(mouseX, mouseY,
                this.geometry.listX() - PhiSkew.offset(height),
                this.geometry.listY(), this.geometry.usableWidth(), height);
    }

    private boolean insideBackButton(int mouseX, int mouseY) {
        return mouseX >= this.geometry.backButtonX()
                && mouseX <= this.geometry.backButtonX() + this.geometry.backButtonSize()
                && mouseY >= this.geometry.backButtonY()
                && mouseY <= this.geometry.backButtonY() + this.geometry.backButtonSize();
    }

    private static boolean containsField(PhiSearchField field, int mouseX, int mouseY) {
        return PhiSkew.contains(mouseX, mouseY, field.getX(), field.getY(),
                field.getWidth(), field.getHeight());
    }

    private float getApplyButtonHeight() {
        return 28.0F * this.geometry.uiScale();
    }

    private float centeredCardHeight(float desiredHeight) {
        float areaTop = this.geometry.bodyTop();
        float areaBottom = this.geometry.contentBottom()
                - getApplyButtonHeight() - 8.0F * this.geometry.uiScale();
        float available = Math.max(0.0F, areaBottom - areaTop);
        float minimum = Math.min(32.0F * this.geometry.uiScale(), available);
        return Math.max(minimum, Math.min(desiredHeight, available));
    }

    private float centeredCardTop(float cardHeight) {
        float areaTop = this.geometry.bodyTop();
        float areaBottom = this.geometry.contentBottom()
                - getApplyButtonHeight() - 8.0F * this.geometry.uiScale();
        return ProfileRenderer.centeredTop(areaTop, areaBottom - areaTop, cardHeight);
    }

    private static int countDefaults(PhiProfilePlan plan) {
        int count = 0;
        for (String note : plan.getNotes()) {
            if (note.startsWith("default_")) {
                count++;
            }
        }
        return count;
    }
}
