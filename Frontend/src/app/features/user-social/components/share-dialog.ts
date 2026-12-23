import { Component, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Field } from '../../../shared/ui/field';
import { Modal } from '../../../shared/ui/modal';
import { Action } from '../../../shared/util/async-state';
import { Post, Visibility } from '../models/post.model';
import { PostService } from '../services/post.service';

@Component({
  selector: 'app-share-dialog',
  imports: [ReactiveFormsModule, Field, Modal],
  template: `
    <app-modal [open]="true" heading="Partager la publication" (closed)="closed.emit()">
      <form class="space-y-4" [formGroup]="form" (ngSubmit)="submit()">
        <app-field label="Commentaire (facultatif)" [control]="form.controls.comment">
          <textarea class="input" rows="3" formControlName="comment"></textarea>
        </app-field>
        <app-field label="Visibilité" [control]="form.controls.visibility">
          <select class="input" formControlName="visibility">
            <option value="PUBLIC">Public</option>
            <option value="FOLLOWERS">Mes abonnés</option>
          </select>
        </app-field>
        <div class="flex justify-end">
          <button type="submit" class="btn btn-primary" [disabled]="action.busy()">Partager</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class ShareDialog {
  private readonly posts = inject(PostService);
  protected readonly action = new Action();
  readonly post = input.required<Post>();
  readonly shared = output<Post>();
  readonly closed = output<void>();

  protected readonly form = inject(NonNullableFormBuilder).group({
    comment: ['', Validators.maxLength(5000)],
    visibility: ['PUBLIC' as Visibility],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { comment, visibility } = this.form.getRawValue();
    this.action.run(this.posts.share(this.post().id, { comment: comment.trim() || null, visibility }), {
      success: 'Publication partagée.',
      done: (share) => this.shared.emit(share),
    });
  }
}
